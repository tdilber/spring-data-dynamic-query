package com.beyt.jdq.jpa.resolver.expression;

import com.beyt.jdq.core.annotation.EnableDynamicQueryArgumentResolvers;
import com.beyt.jdq.core.model.enums.ArgumentResolverStyle;
import org.springframework.boot.test.context.TestConfiguration;

/**
 * Switches the test application to the expression style. It is a test configuration, so it is only part of the
 * contexts that name it; every other test keeps the default style.
 */
@TestConfiguration
@EnableDynamicQueryArgumentResolvers(style = ArgumentResolverStyle.EXPRESSION)
public class ExpressionStyleTestConfig {
}
