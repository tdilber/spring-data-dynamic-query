package com.beyt.jdq.core.annotation;

import com.beyt.jdq.core.config.ArgumentResolverStyleRegistrar;
import com.beyt.jdq.core.config.ArgumentResolversInitConfig;
import com.beyt.jdq.core.model.enums.ArgumentResolverStyle;
import com.beyt.jdq.core.resolver.CriteriaListArgumentResolver;
import com.beyt.jdq.core.resolver.DynamicQueryArgumentResolver;
import org.springframework.context.annotation.Import;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.RUNTIME)
@Import({ArgumentResolversInitConfig.class, CriteriaListArgumentResolver.class, DynamicQueryArgumentResolver.class, ArgumentResolverStyleRegistrar.class})
@Target({ElementType.TYPE})
public @interface EnableDynamicQueryArgumentResolvers {

    /**
     * How {@code CriteriaList} and {@code DynamicQuery} controller parameters are read from the request.
     * The default is the original style, so nothing changes unless another style is chosen.
     *
     * @return the request parameter style
     */
    ArgumentResolverStyle style() default ArgumentResolverStyle.INDEXED;
}
