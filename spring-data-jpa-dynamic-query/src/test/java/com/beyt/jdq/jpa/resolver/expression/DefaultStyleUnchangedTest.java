package com.beyt.jdq.jpa.resolver.expression;

import com.beyt.jdq.core.model.enums.ArgumentResolverStyle;
import com.beyt.jdq.core.resolver.expression.ArgumentResolverSettings;
import com.beyt.jdq.core.resolver.expression.ExpressionCriteriaListArgumentResolver;
import com.beyt.jdq.core.resolver.expression.ExpressionDynamicQueryArgumentResolver;
import com.beyt.jdq.jpa.BaseTestInstance;
import com.beyt.jdq.jpa.TestApplication;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.contains;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * An application that does not choose a style keeps the original one, and nothing of the expression style is active.
 * <p>
 * The property only gives this test an application context of its own. Without it the test would share a cached
 * context with other tests of the same configuration, and the tables of that context may already be dropped.
 */
@AutoConfigureMockMvc
@SpringBootTest(classes = TestApplication.class, properties = "jdq.test.context=default-style")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class DefaultStyleUnchangedTest extends BaseTestInstance {

    @Autowired
    private ApplicationContext context;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void theDefaultStyleIsIndexedAndNoExpressionResolverIsRegistered() {
        assertEquals(ArgumentResolverStyle.INDEXED, context.getBean(ArgumentResolverSettings.class).getStyle());
        assertTrue(context.getBeansOfType(ExpressionCriteriaListArgumentResolver.class).isEmpty());
        assertTrue(context.getBeansOfType(ExpressionDynamicQueryArgumentResolver.class).isEmpty());
    }

    @Test
    void indexedParametersWorkAsBefore() throws Exception {
        mockMvc.perform(get("/test-api/course/as-page")
                        .param("key0", "name").param("operation0", "CONTAIN").param("values0", "Calculus")
                        .param("orderBy0", "name").param("orderByDirection0", "desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].name", contains("Calculus II", "Calculus I")));
    }

    /**
     * As before, request parameters the indexed style does not know are not read.
     */
    @Test
    void expressionParametersAreNotRead() throws Exception {
        mockMvc.perform(get("/test-api/course/as-page").param("where", "name:contains:Calculus").param("sort", "-name").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(10));
    }
}
