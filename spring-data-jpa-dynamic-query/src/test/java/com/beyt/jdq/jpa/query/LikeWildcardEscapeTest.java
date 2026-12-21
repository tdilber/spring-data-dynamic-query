package com.beyt.jdq.jpa.query;

import com.beyt.jdq.core.model.Criteria;
import com.beyt.jdq.core.model.CriteriaList;
import com.beyt.jdq.core.model.enums.CriteriaOperator;
import com.beyt.jdq.jpa.BaseTestInstance;
import com.beyt.jdq.jpa.TestApplication;
import com.beyt.jdq.jpa.testenv.entity.school.Course;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * CONTAIN, DOES_NOT_CONTAIN, START_WITH and END_WITH search for the given text. The LIKE wildcards % and _ inside
 * the text are ordinary characters, not patterns.
 * <p>
 * Besides the ten fixture courses there are three courses with special characters in their name.
 */
@AutoConfigureMockMvc
@SpringBootTest(classes = TestApplication.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class LikeWildcardEscapeTest extends BaseTestInstance {

    private static final String PERCENT = "100% Java";
    private static final String UNDERSCORE = "Snake_Case Naming";
    private static final String BACKSLASH = "Back\\slash Path";

    @Autowired
    private MockMvc mockMvc;

    @BeforeAll
    void addCoursesWithSpecialCharacters() {
        courseRepository.saveAllAndFlush(List.of(Course.of(PERCENT, "percent"), Course.of(UNDERSCORE, "underscore"), Course.of(BACKSLASH, "backslash")));
    }

    private List<String> names(CriteriaOperator operator, Object... values) {
        return courseRepository.findAll(CriteriaList.of(Criteria.of("name", operator, values))).stream().map(Course::getName).sorted().toList();
    }

    @Test
    void containMatchesAPercentSignLiterally() {
        assertEquals(List.of(PERCENT), names(CriteriaOperator.CONTAIN, "%"));
    }

    @Test
    void containMatchesAnUnderscoreLiterally() {
        assertEquals(List.of(UNDERSCORE), names(CriteriaOperator.CONTAIN, "_"));
    }

    @Test
    void containMatchesABackslashLiterally() {
        assertEquals(List.of(BACKSLASH), names(CriteriaOperator.CONTAIN, "\\"));
    }

    @Test
    void containWithSeveralValuesMatchesAnyOfThem() {
        assertEquals(List.of(PERCENT, UNDERSCORE), names(CriteriaOperator.CONTAIN, "%", "_"));
    }

    @Test
    void startWithDoesNotTreatTheValueAsAPattern() {
        assertEquals(List.of(), names(CriteriaOperator.START_WITH, "%Java"));
        assertEquals(List.of(PERCENT), names(CriteriaOperator.START_WITH, "100%"));
        assertEquals(List.of(), names(CriteriaOperator.START_WITH, "_alculus"));
    }

    @Test
    void endWithDoesNotTreatTheValueAsAPattern() {
        assertEquals(List.of(), names(CriteriaOperator.END_WITH, "_ava"));
        assertEquals(List.of(PERCENT), names(CriteriaOperator.END_WITH, "% Java"));
        assertEquals(List.of(), names(CriteriaOperator.END_WITH, "100%"));
    }

    @Test
    void doesNotContainExcludesOnlyRowsWithTheLiteralText() {
        List<String> withoutPercent = names(CriteriaOperator.DOES_NOT_CONTAIN, "%");

        assertEquals(12, withoutPercent.size());
        assertEquals(false, withoutPercent.contains(PERCENT));
        assertEquals(true, withoutPercent.contains(UNDERSCORE));
    }

    @Test
    void ordinarySearchesStillWork() {
        assertEquals(List.of("Calculus I", "Calculus II"), names(CriteriaOperator.CONTAIN, "Calculus"));
        assertEquals(List.of("Physics I", "Physics II"), names(CriteriaOperator.START_WITH, "Physics"));
        assertEquals(List.of("Introduction to Computer Science"), names(CriteriaOperator.END_WITH, "Science"));
    }

    @Test
    void requestParametersAreNotPatternsEither() throws Exception {
        mockMvc.perform(get("/test-api/course").param("key0", "name").param("operation0", "START_WITH").param("values0", "%Chem"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }
}
