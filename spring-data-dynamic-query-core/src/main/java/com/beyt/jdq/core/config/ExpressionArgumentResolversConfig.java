package com.beyt.jdq.core.config;

import com.beyt.jdq.core.resolver.expression.ExpressionCriteriaListArgumentResolver;
import com.beyt.jdq.core.resolver.expression.ExpressionDynamicQueryArgumentResolver;
import org.springframework.core.Ordered;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

/**
 * Adds the expression style resolvers. It is ordered before {@link ArgumentResolversInitConfig}, so for
 * {@code CriteriaList} and {@code DynamicQuery} parameters these resolvers are asked first.
 */
public class ExpressionArgumentResolversConfig implements WebMvcConfigurer, Ordered {

    private final ExpressionCriteriaListArgumentResolver criteriaListArgumentResolver;
    private final ExpressionDynamicQueryArgumentResolver dynamicQueryArgumentResolver;

    public ExpressionArgumentResolversConfig(ExpressionCriteriaListArgumentResolver criteriaListArgumentResolver, ExpressionDynamicQueryArgumentResolver dynamicQueryArgumentResolver) {
        this.criteriaListArgumentResolver = criteriaListArgumentResolver;
        this.dynamicQueryArgumentResolver = dynamicQueryArgumentResolver;
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(criteriaListArgumentResolver);
        resolvers.add(dynamicQueryArgumentResolver);
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 1000;
    }
}
