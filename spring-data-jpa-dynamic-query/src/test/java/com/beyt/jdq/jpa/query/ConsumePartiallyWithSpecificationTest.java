package com.beyt.jdq.jpa.query;

import com.beyt.jdq.jpa.BaseTestInstance;
import com.beyt.jdq.jpa.TestApplication;
import com.beyt.jdq.jpa.testenv.entity.school.Course;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.annotation.DirtiesContext;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(classes = TestApplication.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ConsumePartiallyWithSpecificationTest extends BaseTestInstance {

    /**
     * Every page is read with the given specification, the first one included.
     */
    @Test
    void consumePartiallyWithSpecificationFiltersEveryPage() {
        Specification<Course> moreThanFifty = (root, query, builder) -> builder.greaterThan(root.get("maxStudentCount"), 50);

        List<Course> consumed = new ArrayList<>();
        courseRepository.consumePartially(moreThanFifty, consumed::addAll, 2);

        assertEquals(List.of(course2, course3, course4, course5, course9), sorted(consumed));
    }

    @Test
    void consumePartiallyWithoutSpecificationReadsEverything() {
        List<Course> consumed = new ArrayList<>();
        courseRepository.consumePartially((Specification<Course>) null, consumed::addAll, 3);

        assertEquals(List.of(course1, course2, course3, course4, course5, course6, course7, course8, course9, course10), sorted(consumed));
    }

    private static List<Course> sorted(List<Course> courses) {
        List<Course> sorted = new ArrayList<>(courses);
        sorted.sort(Comparator.comparing(Course::getId));
        return sorted;
    }
}
