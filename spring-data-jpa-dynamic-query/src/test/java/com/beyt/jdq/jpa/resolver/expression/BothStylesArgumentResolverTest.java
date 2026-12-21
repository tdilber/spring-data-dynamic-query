package com.beyt.jdq.jpa.resolver.expression;

import com.beyt.jdq.core.model.exception.DynamicQueryExpressionException;
import com.beyt.jdq.jpa.BaseTestInstance;
import com.beyt.jdq.jpa.TestApplication;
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

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Style BOTH: a request in the indexed style and the same request in the expression style get the same answer.
 * This is what lets clients move from one style to the other one by one.
 */
@AutoConfigureMockMvc
@SpringBootTest(classes = {TestApplication.class, BothStylesTestConfig.class})
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class BothStylesArgumentResolverTest extends BaseTestInstance {

    private static final String COURSES = "/test-api/course";
    private static final String COURSES_AS_PAGE = "/test-api/course/as-page";
    private static final String ADMINS_AS_LIST = "/test-api/course/as-list";

    @Autowired
    private MockMvc mockMvc;

    /**
     * Every request of the existing indexed style test (S10_Argument_Resolvers) next to its expression form.
     */
    @Test
    void criteriaListRequestsGiveTheSameAnswerInBothStyles() throws Exception {
        assertSameCourses(2, "name:contains:Calculus", "key0", "name", "operation0", "CONTAIN", "values0", "Calculus");
        assertSameCourses(0, "name:!contains:I", "key0", "name", "operation0", "DOES_NOT_CONTAIN", "values0", "I");
        assertSameCourses(1, "name:ends:Science", "key0", "name", "operation0", "END_WITH", "values0", "Science");
        assertSameCourses(2, "name:starts:Physics", "key0", "name", "operation0", "START_WITH", "values0", "Physics");
        assertSameCourses(5, "active:!null", "key0", "active", "operation0", "SPECIFIED", "values0", "true");
        assertSameCourses(5, "active:null", "key0", "active", "operation0", "SPECIFIED", "values0", "false");
        assertSameCourses(1, "name:eq:Calculus I", "key0", "name", "operation0", "EQUAL", "values0", "Calculus I");
        assertSameCourses(0, "startDate:eq:2015-06-18", "key0", "startDate", "operation0", "EQUAL", "values0", "2015-06-18");
        assertSameCourses(1, "maxStudentCount:eq:54", "key0", "maxStudentCount", "operation0", "EQUAL", "values0", "54");
        assertSameCourses(9, "name:!eq:Introduction to Computer Science", "key0", "name", "operation0", "NOT_EQUAL", "values0", "Introduction to Computer Science");
        assertSameCourses(5, "id:gt:5", "key0", "id", "operation0", "GREATER_THAN", "values0", "5");
        assertSameCourses(8, "startDate:gt:2015-06-18", "key0", "startDate", "operation0", "GREATER_THAN", "values0", "2015-06-18");
        assertSameCourses(3, "id:ge:8", "key0", "id", "operation0", "GREATER_THAN_OR_EQUAL", "values0", "8");
        assertSameCourses(4, "startDate:ge:2019-06-18", "key0", "startDate", "operation0", "GREATER_THAN_OR_EQUAL", "values0", "2019-06-18");
        assertSameCourses(3, "maxStudentCount:lt:40", "key0", "maxStudentCount", "operation0", "LESS_THAN", "values0", "40");
        assertSameCourses(4, "maxStudentCount:le:40", "key0", "maxStudentCount", "operation0", "LESS_THAN_OR_EQUAL", "values0", "40");
    }

    @Test
    void severalValuesAndConditionsGiveTheSameAnswerInBothStyles() throws Exception {
        assertSameCourses(2, "name:eq:Calculus I,Physics I",
                "key0", "name", "operation0", "EQUAL", "values0", "Calculus I", "values0", "Physics I");
        assertSameCourses(1, "name:contains:Calculus;maxStudentCount:gt:100",
                "key0", "name", "operation0", "CONTAIN", "values0", "Calculus",
                "key1", "maxStudentCount", "operation1", "GREATER_THAN", "values1", "100");
        // OR in the indexed style is a condition of its own with an empty key and value
        assertSameCourses(4, "name:starts:Physics;or;name:starts:Calculus",
                "key0", "name", "operation0", "START_WITH", "values0", "Physics",
                "key1", "", "operation1", "OR", "values1", "",
                "key2", "name", "operation2", "START_WITH", "values2", "Calculus");
    }

    @Test
    void dynamicQueryRequestsGiveTheSameAnswerInBothStyles() throws Exception {
        String indexed = body(request(ADMINS_AS_LIST,
                "select0", "id", "selectAs0", "adminId",
                "select1", "username", "selectAs1", "adminUsername",
                "select2", "roles.id", "selectAs2", "roleId",
                "select3", "roles.name", "selectAs3", "roleName",
                "select4", "roles.roleAuthorizations.authorization.id", "selectAs4", "authorizationId",
                "select5", "roles.roleAuthorizations.authorization.name", "selectAs5", "authorizationName",
                "select6", "roles.roleAuthorizations.authorization.menuIcon", "selectAs6", "menuIcon",
                "orderBy0", "roles.id", "orderByDirection0", "desc",
                "page", "1", "pageSize", "2",
                "key0", "roles.roleAuthorizations.authorization.menuIcon", "operation0", "START_WITH", "values0", "icon"));
        String expression = body(request(ADMINS_AS_LIST,
                "select", "id:adminId,username:adminUsername,roles.id:roleId,roles.name:roleName,"
                        + "roles.roleAuthorizations.authorization.id:authorizationId,"
                        + "roles.roleAuthorizations.authorization.name:authorizationName,"
                        + "roles.roleAuthorizations.authorization.menuIcon:menuIcon",
                "sort", "-roles.id",
                "page", "1", "size", "2",
                "where", "roles.roleAuthorizations.authorization.menuIcon:starts:icon"));

        assertEquals(indexed, expression);
        assertTrue(indexed.contains("\"adminUsername\":\"admin3\"") && indexed.contains("\"adminUsername\":\"admin2\""), indexed);
    }

    @Test
    void pagedRequestsGiveTheSameAnswerInBothStyles() throws Exception {
        String indexed = body(request(COURSES_AS_PAGE,
                "key0", "maxStudentCount", "operation0", "GREATER_THAN", "values0", "50",
                "orderBy0", "name", "orderByDirection0", "desc", "page", "1", "pageSize", "2"));
        String expression = body(request(COURSES_AS_PAGE,
                "where", "maxStudentCount:gt:50", "sort", "-name", "page", "1", "size", "2"));

        assertEquals(indexed, expression);
        assertTrue(indexed.contains("\"totalElements\":5"), indexed);
    }

    /**
     * A request without any expression parameter is handled by the original resolver, with all of its behaviour.
     * In the indexed style the mere presence of "distinct" switches it on, whatever its value is.
     */
    @Test
    void indexedRequestsBehaveExactlyAsBefore() throws Exception {
        mockMvc.perform(request(COURSES_AS_PAGE, "select0", "active", "distinct", "false"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content.length()").value(3));
        mockMvc.perform(request(COURSES_AS_PAGE, "select", "active", "distinct", "false"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content.length()").value(10));
        mockMvc.perform(request(COURSES_AS_PAGE))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content.length()").value(10));
    }

    @Test
    void mixingTheStylesInOneRequestIsRejected() throws Exception {
        assertMixedRequest(request(COURSES, "where", "name:contains:Calculus", "key0", "name", "operation0", "CONTAIN", "values0", "Calculus"));
        assertMixedRequest(request(COURSES_AS_PAGE, "where", "name:contains:Calculus", "pageSize", "5"));
        assertMixedRequest(request(COURSES_AS_PAGE, "sort", "name", "orderBy0", "name", "orderByDirection0", "asc"));
        assertMixedRequest(request(COURSES_AS_PAGE, "size", "5", "select0", "name"));
    }

    @Test
    void invalidExpressionIsABadRequest() throws Exception {
        mockMvc.perform(request(COURSES, "where", "name:like:Calculus")).andExpect(status().isBadRequest());
    }

    private void assertSameCourses(int expectedCount, String where, String... indexedParameters) throws Exception {
        String indexed = body(request(COURSES, indexedParameters));
        String expression = body(request(COURSES, "where", where));

        assertEquals(indexed, expression, where);
        assertEquals(expectedCount, indexed.split("\"id\":", -1).length - 1, where + " -> " + indexed);
    }

    private void assertMixedRequest(MockHttpServletRequestBuilder request) throws Exception {
        MvcResult result = mockMvc.perform(request).andExpect(status().isBadRequest()).andReturn();

        DynamicQueryExpressionException exception = assertInstanceOf(DynamicQueryExpressionException.class, result.getResolvedException());
        assertTrue(exception.getMessage().contains("one style per request"), exception.getMessage());
    }

    private String body(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private static MockHttpServletRequestBuilder request(String url, String... namesAndValues) {
        MockHttpServletRequestBuilder request = get(url);
        for (int i = 0; i < namesAndValues.length; i += 2) {
            request.param(namesAndValues[i], namesAndValues[i + 1]);
        }
        return request;
    }
}
