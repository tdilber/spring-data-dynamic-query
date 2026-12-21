package com.beyt.jdq.elasticsearch.tests;

import com.beyt.jdq.core.model.CriteriaList;
import com.beyt.jdq.core.model.DynamicQuery;
import com.beyt.jdq.elasticsearch.ElasticsearchTestApplication;
import com.beyt.jdq.elasticsearch.entity.Course;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * A query without any filter returns everything.
 */
@AutoConfigureMockMvc
@SpringBootTest(classes = ElasticsearchTestApplication.class)
@ActiveProfiles("estest")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class UnfilteredQueryTest extends BaseElasticsearchJoinTestInstance {

    @Autowired
    private MockMvc mockMvc;

    private List<Course> allCourses() {
        return List.of(course1, course2, course3, course4, course5, course6, course7, course8, course9, course10);
    }

    @Test
    void emptyCriteriaListReturnsEverything() {
        assertEquals(allCourses(), sorted(courseRepository.findAll(CriteriaList.of())));
        assertEquals(10, courseRepository.findAll(CriteriaList.of(), PageRequest.of(0, 4)).getTotalElements());
        assertEquals(10, courseRepository.count(CriteriaList.of()));

        List<Course> consumed = new ArrayList<>();
        courseRepository.consumePartially(CriteriaList.of(), consumed::addAll, 4);
        assertEquals(allCourses(), sorted(consumed));
    }

    @Test
    void emptyDynamicQueryReturnsEverything() {
        assertEquals(allCourses(), sorted(courseRepository.findAll(new DynamicQuery())));
        assertEquals(10, courseRepository.findAllAsPage(new DynamicQuery()).getTotalElements());
    }

    @Test
    void requestWithoutFilterParameters() throws Exception {
        mockMvc.perform(get("/elasticsearch-test-api/course"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(10));
    }

    private static List<Course> sorted(List<Course> courses) {
        List<Course> sorted = new ArrayList<>(courses);
        sorted.sort(Comparator.comparing(Course::getId));
        return sorted;
    }
}
