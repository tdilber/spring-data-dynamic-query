package com.beyt.jdq.jpa.resolver.expression;

import com.beyt.jdq.core.annotation.EnableDynamicQueryArgumentResolvers;
import com.beyt.jdq.core.config.ArgumentResolversInitConfig;
import com.beyt.jdq.core.config.ExpressionArgumentResolversConfig;
import com.beyt.jdq.core.model.enums.ArgumentResolverStyle;
import com.beyt.jdq.core.resolver.CriteriaListArgumentResolver;
import com.beyt.jdq.core.resolver.DynamicQueryArgumentResolver;
import com.beyt.jdq.core.resolver.expression.ArgumentResolverSettings;
import com.beyt.jdq.core.resolver.expression.ExpressionCriteriaListArgumentResolver;
import com.beyt.jdq.core.resolver.expression.ExpressionDynamicQueryArgumentResolver;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.OrderComparator;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * How the style of {@link EnableDynamicQueryArgumentResolvers} decides what is registered. No database and no web
 * server are needed: the small configuration classes below are loaded on their own.
 */
class ArgumentResolverStyleRegistrarTest {

    @EnableDynamicQueryArgumentResolvers
    static class DefaultStyle {
    }

    @EnableDynamicQueryArgumentResolvers(style = ArgumentResolverStyle.INDEXED)
    static class IndexedStyle {
    }

    @EnableDynamicQueryArgumentResolvers(style = ArgumentResolverStyle.EXPRESSION)
    static class ExpressionStyle {
    }

    @EnableDynamicQueryArgumentResolvers(style = ArgumentResolverStyle.BOTH)
    static class BothStyles {
    }

    /**
     * An enable annotation that contains the resolvers annotation, the way @EnableMongoDbDynamicQuery does.
     */
    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.TYPE)
    @EnableDynamicQueryArgumentResolvers
    @interface EnableSomethingWithResolvers {
    }

    @EnableSomethingWithResolvers
    static class ComposedOnly {
    }

    @EnableSomethingWithResolvers
    @EnableDynamicQueryArgumentResolvers(style = ArgumentResolverStyle.EXPRESSION)
    static class ComposedWithExplicitStyle {
    }

    @Test
    void defaultStyleRegistersOnlyTheOriginalResolvers() {
        for (Class<?> configuration : List.of(DefaultStyle.class, IndexedStyle.class, ComposedOnly.class)) {
            try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext(configuration)) {
                assertEquals(ArgumentResolverStyle.INDEXED, context.getBean(ArgumentResolverSettings.class).getStyle());
                assertNotNull(context.getBean(CriteriaListArgumentResolver.class));
                assertNotNull(context.getBean(DynamicQueryArgumentResolver.class));
                assertTrue(context.getBeansOfType(ExpressionCriteriaListArgumentResolver.class).isEmpty());
                assertTrue(context.getBeansOfType(ExpressionDynamicQueryArgumentResolver.class).isEmpty());
                assertEquals(1, context.getBeansOfType(WebMvcConfigurer.class).size());
            }
        }
    }

    @Test
    void otherStylesAddTheExpressionResolversInFrontOfTheOriginalOnes() {
        for (Class<?> configuration : List.of(ExpressionStyle.class, BothStyles.class)) {
            try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext(configuration)) {
                assertNotNull(context.getBean(ExpressionCriteriaListArgumentResolver.class));
                assertNotNull(context.getBean(ExpressionDynamicQueryArgumentResolver.class));
                // the original resolvers stay, style BOTH hands indexed requests to them
                assertNotNull(context.getBean(CriteriaListArgumentResolver.class));
                assertNotNull(context.getBean(DynamicQueryArgumentResolver.class));

                List<WebMvcConfigurer> configurers = new ArrayList<>(context.getBeansOfType(WebMvcConfigurer.class).values());
                OrderComparator.sort(configurers);
                assertInstanceOf(ExpressionArgumentResolversConfig.class, configurers.get(0));
                assertInstanceOf(ArgumentResolversInitConfig.class, configurers.get(1));
            }
        }
    }

    @Test
    void styleIsReadFromTheAnnotation() {
        assertStyle(ArgumentResolverStyle.EXPRESSION, ExpressionStyle.class);
        assertStyle(ArgumentResolverStyle.BOTH, BothStyles.class);
    }

    @Test
    void explicitAnnotationWinsOverTheOneInsideAnotherAnnotation() {
        assertStyle(ArgumentResolverStyle.EXPRESSION, ComposedWithExplicitStyle.class);
    }

    @Test
    void chosenStyleWinsOverTheDefaultOfAnotherConfigurationClassInAnyOrder() {
        assertStyle(ArgumentResolverStyle.EXPRESSION, DefaultStyle.class, ExpressionStyle.class);
        assertStyle(ArgumentResolverStyle.EXPRESSION, ExpressionStyle.class, DefaultStyle.class);
        assertStyle(ArgumentResolverStyle.BOTH, ComposedOnly.class, BothStyles.class);
        assertStyle(ArgumentResolverStyle.BOTH, BothStyles.class, ComposedOnly.class);
        assertStyle(ArgumentResolverStyle.EXPRESSION, ExpressionStyle.class, ComposedWithExplicitStyle.class);
    }

    @Test
    void twoDifferentStylesAreAConfigurationError() {
        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> new AnnotationConfigApplicationContext(ExpressionStyle.class, BothStyles.class).close());

        assertTrue(exception.getMessage().contains("two different styles"), exception.getMessage());
    }

    private static void assertStyle(ArgumentResolverStyle expected, Class<?>... configurations) {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext(configurations)) {
            assertEquals(expected, context.getBean(ArgumentResolverSettings.class).getStyle());
        }
    }
}
