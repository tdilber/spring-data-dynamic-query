package com.beyt.jdq.mongodb.tests;

import com.beyt.jdq.core.model.Criteria;
import com.beyt.jdq.core.model.CriteriaList;
import com.beyt.jdq.core.model.DynamicQuery;
import com.beyt.jdq.core.model.enums.CriteriaOperator;
import com.beyt.jdq.core.model.enums.Order;
import com.beyt.jdq.core.model.exception.DynamicQueryIllegalArgumentException;
import com.beyt.jdq.mongodb.MongoTestApplication;
import com.beyt.jdq.mongodb.entity.Course;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.function.Executable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.util.Pair;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * A criteria key is a field name. A key that is a MongoDB operator (for example $where, which runs JavaScript on the
 * server) must be rejected before any query is sent.
 */
@AutoConfigureMockMvc
@SpringBootTest(classes = MongoTestApplication.class)
@ActiveProfiles("mongotest")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class FieldNameSafetyTest extends BaseMongoJoinTestInstance {

    private static final Criteria JAVASCRIPT = Criteria.of("$where", CriteriaOperator.EQUAL, "this.maxStudentCount > 100");

    @Autowired
    private MockMvc mockMvc;

    @Test
    void operatorAsCriteriaKeyIsRejected() {
        assertRejected(() -> courseRepository.findAll(CriteriaList.of(JAVASCRIPT)));
        assertRejected(() -> courseRepository.findAll(CriteriaList.of(JAVASCRIPT), PageRequest.of(0, 5)));
        assertRejected(() -> courseRepository.count(CriteriaList.of(JAVASCRIPT)));
        assertRejected(() -> courseRepository.findAll(DynamicQuery.of(CriteriaList.of(JAVASCRIPT))));
        assertRejected(() -> courseRepository.findAllAsPage(DynamicQuery.of(CriteriaList.of(JAVASCRIPT))));
    }

    @Test
    void operatorInsideParenthesesOrAfterOrIsRejected() {
        assertRejected(() -> courseRepository.findAll(CriteriaList.of(
                Criteria.of("", CriteriaOperator.PARENTHES, CriteriaList.of(JAVASCRIPT)))));
        assertRejected(() -> courseRepository.findAll(CriteriaList.of(
                Criteria.of("name", CriteriaOperator.EQUAL, "Calculus I"), Criteria.OR(), JAVASCRIPT)));
    }

    @Test
    void operatorAsNestedPathSegmentIsRejected() {
        assertRejected(() -> courseRepository.findAll(CriteriaList.of(Criteria.of("name.$ne", CriteriaOperator.EQUAL, "x"))));
        assertRejected(() -> courseRepository.findAll(CriteriaList.of(Criteria.of("students<$where", CriteriaOperator.EQUAL, "x"))));
    }

    @Test
    void operatorInSelectOrOrderByIsRejected() {
        DynamicQuery select = new DynamicQuery();
        select.getSelect().add(Pair.of("$$ROOT", "name"));
        assertRejected(() -> courseRepository.findAll(select, Course.class));

        DynamicQuery alias = new DynamicQuery();
        alias.getSelect().add(Pair.of("name", "$name"));
        assertRejected(() -> courseRepository.findAll(alias, Course.class));

        DynamicQuery orderBy = new DynamicQuery();
        orderBy.getOrderBy().add(Pair.of("$natural", Order.ASC));
        assertRejected(() -> courseRepository.findAll(orderBy));
    }

    @Test
    void operatorFromRequestParametersIsRejected() {
        assertRejected(() -> mockMvc.perform(get("/mongo-test-api/course")
                .param("key0", "$where").param("operation0", "EQUAL").param("values0", "this.maxStudentCount > 100")));
    }

    @Test
    void ordinaryFieldNamesStillWork() {
        assertEquals(List.of(course2), courseRepository.findAll(CriteriaList.of(Criteria.of("name", CriteriaOperator.EQUAL, "Calculus I"))));
        assertEquals(3, courseRepository.findAll(CriteriaList.of(Criteria.of("maxStudentCount", CriteriaOperator.GREATER_THAN, 100))).size());
    }

    private static void assertRejected(Executable executable) {
        Throwable thrown = assertThrows(Throwable.class, executable);
        for (Throwable current = thrown; current != null; current = current.getCause()) {
            if (current instanceof DynamicQueryIllegalArgumentException) {
                return;
            }
        }
        fail("Expected DynamicQueryIllegalArgumentException but got: " + thrown);
    }
}
