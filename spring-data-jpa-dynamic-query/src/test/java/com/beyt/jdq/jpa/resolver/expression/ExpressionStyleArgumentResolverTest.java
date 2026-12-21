package com.beyt.jdq.jpa.resolver.expression;

import com.beyt.jdq.core.model.exception.DynamicQueryExpressionException;
import com.beyt.jdq.jpa.BaseTestInstance;
import com.beyt.jdq.jpa.TestApplication;
import com.beyt.jdq.jpa.TestUtil;
import com.beyt.jdq.jpa.presetation.S9_Query_Builder;
import com.beyt.jdq.jpa.testenv.entity.school.Course;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

import static org.hamcrest.Matchers.contains;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The expression style: {@code where=name:contains:Ali;age:ge:18&sort=-age&page=0&size=20}.
 * <p>
 * Courses 1-10 come from {@link BaseTestInstance}; {@link #SPECIAL} is added here.
 */
@AutoConfigureMockMvc
@SpringBootTest(classes = {TestApplication.class, ExpressionStyleTestConfig.class})
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ExpressionStyleArgumentResolverTest extends BaseTestInstance {

    private static final String COURSES = "/test-api/course";
    private static final String COURSES_AS_PAGE = "/test-api/course/as-page";
    private static final String ADMINS_AS_LIST = "/test-api/course/as-list";

    /**
     * A name with every character that has a meaning in the expression.
     */
    private static final String SPECIAL = "Çağrı; (x, y): 'q' or a;b";

    @Autowired
    private MockMvc mockMvc;

    private Course special;

    @BeforeAll
    void addCourseWithSpecialCharacters() {
        special = courseRepository.saveAndFlush(Course.of(SPECIAL, "special"));
    }

    // ------------------------------------------------------------------------------------------------
    // where
    // ------------------------------------------------------------------------------------------------

    @Test
    void operators() throws Exception {
        assertEquals(List.of(course2, course3), courses("name:contains:Calculus"));
        assertEquals(List.of(course1), courses("name:ends:Science"));
        assertEquals(List.of(course4, course5), courses("name:starts:Physics"));
        assertEquals(List.of(course2), courses("name:eq:Calculus I"));
        assertEquals(List.of(course9), courses("maxStudentCount:eq:54"));
        assertEquals(List.of(course3, course4, course5), courses("maxStudentCount:gt:60"));
        assertEquals(List.of(course2, course3, course4, course5), courses("maxStudentCount:ge:60"));
        assertEquals(List.of(course7, course8, course10), courses("maxStudentCount:lt:40"));
        assertEquals(List.of(course6, course7, course8, course10), courses("maxStudentCount:le:40"));
        assertEquals(List.of(course5, course6, course7, course10), courses("startDate:ge:2019-06-18"));
        assertEquals(List.of(course1, course2, course8, course9, course10), courses("active:!null"));
        assertEquals(List.of(course3, course4, course5, course6, course7, special), courses("active:null"));
        assertEquals(List.of(special), courses("name:!contains:I"));
        assertEquals(10, courses("name:!eq:Calculus I").size());
    }

    @Test
    void severalValues() throws Exception {
        assertEquals(List.of(course2, course4), courses("name:eq:Calculus I,Physics I"));
        assertEquals(List.of(course2, course3, course6, course7), courses("name:contains:Calculus,Chemistry"));
        assertEquals(List.of(course1, course3, course5, course6, course7, course8, course9, course10, special), courses("name:!eq:Calculus I,Physics I"));
    }

    @Test
    void conditionsAreCombinedWithAnd() throws Exception {
        assertEquals(List.of(course3), courses("name:contains:Calculus;maxStudentCount:gt:100"));
        assertEquals(List.of(course2), courses("name:contains:Calculus;maxStudentCount:le:100;active:!null"));
    }

    @Test
    void or() throws Exception {
        assertEquals(List.of(course2, course3, course4, course5), courses("name:starts:Physics;or;name:starts:Calculus"));
        // (Calculus AND more than 100) OR (Biology AND less than 50)
        assertEquals(List.of(course3, course8), courses("name:contains:Calculus;maxStudentCount:gt:100;or;name:contains:Biology;maxStudentCount:lt:50"));
    }

    @Test
    void parentheses() throws Exception {
        // more than 60 AND (Calculus OR Physics)
        assertEquals(List.of(course3, course4, course5), courses("maxStudentCount:gt:60;(name:contains:Calculus;or;name:contains:Physics)"));
        // without the parentheses: (more than 60 AND Calculus) OR Physics
        assertEquals(List.of(course3, course4, course5), courses("maxStudentCount:gt:60;name:contains:Calculus;or;name:contains:Physics"));
        assertEquals(List.of(course2, course3, course4, course5), courses("maxStudentCount:gt:100;or;(name:contains:Calculus;or;name:contains:Physics)"));
        // nested
        assertEquals(List.of(course2, course8), courses("active:!null;(name:eq:Calculus I;or;(name:contains:Biology;(maxStudentCount:lt:30;or;maxStudentCount:gt:500)))"));
    }

    @Test
    void conditionsOnJoinedFields() throws Exception {
        assertEquals(List.of(course1, course2), courses("students.name:eq:John Doe"));
        assertEquals(List.of(course1, course2), courses("students<name:eq:John Doe"));
        assertEquals(List.of(course1, course2), courses("students.address.city:eq:New York"));
    }

    // ------------------------------------------------------------------------------------------------
    // Base64 values
    // ------------------------------------------------------------------------------------------------

    @Test
    void base64ValueIsTheSameAsThePlainValue() throws Exception {
        assertEquals(List.of(course2, course3), courses("name:contains::" + base64("Calculus")));
        assertEquals(List.of(course2, course4), courses("name:eq::" + base64("Calculus I") + "," + base64("Physics I")));
        assertEquals(List.of(course3), courses("name:contains::" + base64("Calculus") + ";maxStudentCount:gt:100"));
    }

    @Test
    void anyTextCanBeSearchedWithBase64() throws Exception {
        assertEquals(List.of(special), courses("name:eq::" + base64(SPECIAL)));
        assertEquals(List.of(special), courses("name:contains::" + base64("; (x, y): 'q' or a;b")));
        assertEquals(List.of(special), courses("name:starts::" + Base64.getEncoder().encodeToString("Çağrı;".getBytes(StandardCharsets.UTF_8))));
        assertEquals(List.of(special), courses("(name:ends::" + base64("a;b") + ";or;name:eq:nothing);active:null"));
        assertEquals(List.of(), courses("name:eq::" + base64("Çağrı; (x, y): 'q' or a;c")));
    }

    // ------------------------------------------------------------------------------------------------
    // select / sort / page / size / distinct
    // ------------------------------------------------------------------------------------------------

    @Test
    void sortPageAndSize() throws Exception {
        mockMvc.perform(get(COURSES_AS_PAGE).param("where", "maxStudentCount:ge:50").param("sort", "-maxStudentCount,name").param("page", "0").param("size", "4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].name", contains("Calculus II", "Physics I", "Physics II", "Calculus I")))
                .andExpect(jsonPath("$.totalElements").value(6))
                .andExpect(jsonPath("$.totalPages").value(2));

        mockMvc.perform(get(COURSES_AS_PAGE).param("where", "maxStudentCount:ge:50").param("sort", "-maxStudentCount,name").param("page", "1").param("size", "4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].name", contains("Biology II", "Introduction to Computer Science")))
                .andExpect(jsonPath("$.totalElements").value(6));
    }

    @Test
    void sizeWithoutPageIsTheFirstPage() throws Exception {
        mockMvc.perform(get(COURSES_AS_PAGE).param("sort", "name").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].name", contains("Biology I", "Biology II")))
                .andExpect(jsonPath("$.totalElements").value(11));
    }

    @Test
    void requestWithoutParametersReturnsEverything() throws Exception {
        mockMvc.perform(get(COURSES_AS_PAGE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(11));
    }

    @Test
    void selectWithAliasesOnJoinedFields() throws Exception {
        MvcResult result = mockMvc.perform(get(ADMINS_AS_LIST)
                        .param("select", "id:adminId,username:adminUsername,roles.id:roleId,roles.name:roleName,"
                                + "roles.roleAuthorizations.authorization.id:authorizationId,"
                                + "roles.roleAuthorizations.authorization.name:authorizationName,"
                                // no alias: the last part of the path (menuIcon) is used
                                + "roles.roleAuthorizations.authorization.menuIcon")
                        .param("where", "roles.roleAuthorizations.authorization.menuIcon:starts:icon")
                        .param("sort", "-roles.id")
                        .param("page", "1")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andReturn();

        assertEquals(List.of(new S9_Query_Builder.AuthorizationSummary(3L, "admin3", 3L, "role3", 3L, "auth3", "icon3"),
                        new S9_Query_Builder.AuthorizationSummary(2L, "admin2", 2L, "role2", 2L, "auth2", "icon2")),
                TestUtil.getResultListValue(result.getResponse().getContentAsString(), S9_Query_Builder.AuthorizationSummary[].class));
    }

    /**
     * The eleven courses have three different values of active: true, false and null.
     */
    @Test
    void distinct() throws Exception {
        mockMvc.perform(get(COURSES_AS_PAGE).param("select", "active"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content.length()").value(11));
        mockMvc.perform(get(COURSES_AS_PAGE).param("select", "active").param("distinct", ""))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content.length()").value(3));
        mockMvc.perform(get(COURSES_AS_PAGE).param("select", "active").param("distinct", "true"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content.length()").value(3));
        mockMvc.perform(get(COURSES_AS_PAGE).param("select", "active").param("distinct", "false"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content.length()").value(11));
        assertBadRequest(get(COURSES_AS_PAGE).param("select", "active").param("distinct", "maybe"), "distinct", "not true or false");
    }

    // ------------------------------------------------------------------------------------------------
    // nothing is guessed: 400 Bad Request
    // ------------------------------------------------------------------------------------------------

    @Test
    void invalidExpressionsAreBadRequests() throws Exception {
        assertBadRequest(get(COURSES).param("where", "name:like:Calculus"), "where", "unknown operator 'like'");
        assertBadRequest(get(COURSES).param("where", "name:eq:Calculus I;"), "where", "a condition is expected");
        assertBadRequest(get(COURSES).param("where", "(name:eq:Calculus I"), "where", "never closed");
        assertBadRequest(get(COURSES).param("where", "name:eq:f(x)"), "where", "can not contain '('");
        assertBadRequest(get(COURSES).param("where", "name:eq::Calculus I"), "where", "Base64");
        assertBadRequest(get(COURSES).param("where", "name:eq:a").param("where", "name:eq:b"), "where", "more than once");
        assertBadRequest(get(COURSES_AS_PAGE).param("sort", "name,,id"), "sort", "a field is expected");
        assertBadRequest(get(COURSES_AS_PAGE).param("select", "name:"), "select", "an alias is expected");
        assertBadRequest(get(COURSES_AS_PAGE).param("size", "ten"), "size", "not a number");
        assertBadRequest(get(COURSES_AS_PAGE).param("size", "0"), "size", "1 or greater");
        assertBadRequest(get(COURSES_AS_PAGE).param("size", "5").param("page", "-1"), "page", "0 or greater");
    }

    /**
     * With the expression style a request in the old style is not silently answered without its filter.
     */
    @Test
    void indexedParametersAreRejected() throws Exception {
        assertBadRequest(get(COURSES).param("key0", "name").param("operation0", "CONTAIN").param("values0", "Calculus"), "key0", "indexed parameters are not accepted");
        assertBadRequest(get(COURSES_AS_PAGE).param("pageSize", "5"), "pageSize", "indexed parameters are not accepted");
        assertBadRequest(get(COURSES_AS_PAGE).param("orderBy0", "name").param("orderByDirection0", "asc"), "orderBy0", "indexed parameters are not accepted");
    }

    // ------------------------------------------------------------------------------------------------
    // helpers
    // ------------------------------------------------------------------------------------------------

    private List<Course> courses(String where) throws Exception {
        MockHttpServletRequestBuilder request = get(COURSES);
        if (where != null) {
            request.param("where", where);
        }
        MvcResult result = mockMvc.perform(request).andExpect(status().isOk()).andReturn();
        return TestUtil.getResultListValue(result.getResponse().getContentAsString(StandardCharsets.UTF_8), Course[].class);
    }

    private void assertBadRequest(MockHttpServletRequestBuilder request, String parameter, String messagePart) throws Exception {
        MvcResult result = mockMvc.perform(request).andExpect(status().isBadRequest()).andReturn();

        DynamicQueryExpressionException exception = assertInstanceOf(DynamicQueryExpressionException.class, result.getResolvedException());
        assertEquals(parameter, exception.getParameter());
        assertTrue(exception.getMessage().contains(messagePart), exception.getMessage());
    }

    private static String base64(String text) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }
}
