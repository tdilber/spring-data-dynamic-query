package com.beyt.jdq.jpa.resolver.expression;

import com.beyt.jdq.core.annotation.EnableDynamicQueryArgumentResolvers;
import com.beyt.jdq.core.model.enums.ArgumentResolverStyle;
import org.springframework.boot.test.context.TestConfiguration;

/**
 * Lets the test application accept both styles. Only part of the contexts that name it.
 */
@TestConfiguration
@EnableDynamicQueryArgumentResolvers(style = ArgumentResolverStyle.BOTH)
public class BothStylesTestConfig {
}
