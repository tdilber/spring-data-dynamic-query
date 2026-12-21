package com.beyt.jdq.mongodb.tests;

import com.beyt.jdq.core.annotation.EnableDynamicQueryArgumentResolvers;
import com.beyt.jdq.core.model.enums.ArgumentResolverStyle;
import com.beyt.jdq.mongodb.MongoTestApplication;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The expression style of the argument resolvers ({@code where=name:contains:Ali;age:ge:18}) with MongoDB.
 * The style is chosen with {@code @EnableDynamicQueryArgumentResolvers(style = ...)};
 * here it is declared next to {@code @EnableMongoDbDynamicQuery}, which contains the annotation with its default style.
 */
@AutoConfigureMockMvc
@SpringBootTest(classes = {MongoTestApplication.class, ExpressionStyleArgumentResolverTest.ExpressionStyle.class})
@ActiveProfiles("mongotest")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ExpressionStyleArgumentResolverTest extends BaseMongoJoinTestInstance {

    /**
     * A test configuration: only part of this test, every other test keeps the default style.
     */
    @TestConfiguration
    @EnableDynamicQueryArgumentResolvers(style = ArgumentResolverStyle.EXPRESSION)
    static class ExpressionStyle {
    }

    private static final String COURSES = "/mongo-test-api/course";
    private static final String COURSES_AS_PAGE = "/mongo-test-api/course/as-page";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void conditions() throws Exception {
        assertNames("name:contains:Calculus", "Calculus I", "Calculus II");
        assertNames("name:starts:Physics", "Physics I", "Physics II");
        assertNames("name:eq:Calculus I,Physics I", "Calculus I", "Physics I");
        assertNames("maxStudentCount:gt:60", "Calculus II", "Physics I", "Physics II");
        assertNames("active:!null", "Introduction to Computer Science", "Calculus I", "Biology I", "Biology II", "English Literature I");
        assertNames("name:contains:Calculus;maxStudentCount:gt:100", "Calculus II");
    }

    @Test
    void orAndParentheses() throws Exception {
        assertNames("name:starts:Physics;or;name:starts:Calculus", "Calculus I", "Calculus II", "Physics I", "Physics II");
        assertNames("maxStudentCount:gt:60;(name:contains:Calculus;or;name:contains:Physics)", "Calculus II", "Physics I", "Physics II");
    }

    @Test
    void base64Values() throws Exception {
        assertNames("name:contains::" + base64("Calculus"), "Calculus I", "Calculus II");
        assertNames("name:eq::" + base64("Calculus I") + "," + base64("Physics I"), "Calculus I", "Physics I");
    }

    @Test
    void sortPageAndSize() throws Exception {
        mockMvc.perform(get(COURSES_AS_PAGE).param("where", "maxStudentCount:ge:50").param("sort", "-maxStudentCount,name").param("page", "0").param("size", "4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].name", contains("Calculus II", "Physics I", "Physics II", "Calculus I")))
                .andExpect(jsonPath("$.totalElements").value(6));
    }

    @Test
    void invalidAndIndexedRequestsAreBadRequests() throws Exception {
        mockMvc.perform(get(COURSES).param("where", "name:like:Calculus")).andExpect(status().isBadRequest());
        mockMvc.perform(get(COURSES).param("key0", "name").param("operation0", "CONTAIN").param("values0", "Calculus")).andExpect(status().isBadRequest());
    }

    private void assertNames(String where, String... names) throws Exception {
        mockMvc.perform(get(COURSES).param("where", where))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", containsInAnyOrder(names)));
    }

    private static String base64(String text) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }
}
