package com.beyt.jdq.jpa.query;

import com.beyt.jdq.core.model.Criteria;
import com.beyt.jdq.core.model.CriteriaList;
import com.beyt.jdq.core.model.enums.CriteriaOperator;
import com.beyt.jdq.jpa.BaseTestInstance;
import com.beyt.jdq.jpa.TestApplication;
import com.beyt.jdq.jpa.TestUtil;
import com.beyt.jdq.jpa.testenv.entity.school.Course;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * A query without any filter returns everything. This is what a list screen asks for before the user filters.
 */
@AutoConfigureMockMvc
@SpringBootTest(classes = TestApplication.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class UnfilteredQueryTest extends BaseTestInstance {

    @Autowired
    private MockMvc mockMvc;

    private List<Course> allCourses() {
        return List.of(course1, course2, course3, course4, course5, course6, course7, course8, course9, course10);
    }

    @Test
    void findAllWithEmptyCriteriaList() {
        assertEquals(allCourses(), sorted(courseRepository.findAll(CriteriaList.of())));
        assertEquals(allCourses(), sorted(courseRepository.findAll(new ArrayList<>())));
    }

    @Test
    void findAllWithEmptyCriteriaListAndPageable() {
        Page<Course> page = courseRepository.findAll(CriteriaList.of(), PageRequest.of(0, 4, Sort.by("id")));

        assertEquals(List.of(course1, course2, course3, course4), page.getContent());
        assertEquals(10, page.getTotalElements());
    }

    @Test
    void countWithEmptyCriteriaList() {
        assertEquals(10, courseRepository.count(CriteriaList.of()));
    }

    @Test
    void consumePartiallyWithEmptyCriteriaList() {
        List<Course> consumed = new ArrayList<>();
        courseRepository.consumePartially(CriteriaList.of(), consumed::addAll, 4);

        assertEquals(allCourses(), sorted(consumed));
    }

    /**
     * A request without filter parameters on an endpoint that takes a CriteriaList.
     */
    @Test
    void requestWithoutFilterParameters() throws Exception {
        MvcResult result = mockMvc.perform(get("/test-api/course")).andExpect(status().isOk()).andReturn();

        assertEquals(allCourses(), sorted(TestUtil.getResultListValue(result.getResponse().getContentAsString(), Course[].class)));
    }

    @Test
    void filteredQueriesAreNotAffected() {
        CriteriaList calculus = CriteriaList.of(Criteria.of("name", CriteriaOperator.CONTAIN, "Calculus"));

        assertEquals(List.of(course2, course3), sorted(courseRepository.findAll(calculus)));
        assertEquals(2, courseRepository.count(calculus));
    }

    private static List<Course> sorted(List<Course> courses) {
        List<Course> sorted = new ArrayList<>(courses);
        sorted.sort(Comparator.comparing(Course::getId));
        return sorted;
    }
}
