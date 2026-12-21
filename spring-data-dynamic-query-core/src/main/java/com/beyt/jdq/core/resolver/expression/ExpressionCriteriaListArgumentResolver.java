package com.beyt.jdq.core.resolver.expression;

import com.beyt.jdq.core.model.CriteriaList;
import com.beyt.jdq.core.resolver.CriteriaListArgumentResolver;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * Reads a {@link CriteriaList} controller parameter from the {@code where} request parameter
 * (see {@link QueryExpressionParser}).
 */
public class ExpressionCriteriaListArgumentResolver implements HandlerMethodArgumentResolver {

    private static final String WHERE = "where";
    private static final String[] EXPRESSION_PARAMETERS = {WHERE};
    private static final String[] INDEXED_PARAMETERS = {"key0", "operation0", "values0"};

    private final ArgumentResolverSettings settings;
    private final CriteriaListArgumentResolver indexedResolver;

    public ExpressionCriteriaListArgumentResolver(ArgumentResolverSettings settings, CriteriaListArgumentResolver indexedResolver) {
        this.settings = settings;
        this.indexedResolver = indexedResolver;
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return CriteriaList.class.equals(parameter.getParameterType());
    }

    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer, NativeWebRequest webRequest, WebDataBinderFactory binderFactory) throws Exception {
        if (ExpressionRequest.isIndexedRequest(webRequest, settings.getStyle(), EXPRESSION_PARAMETERS, INDEXED_PARAMETERS)) {
            return indexedResolver.resolveArgument(parameter, mavContainer, webRequest, binderFactory);
        }
        return QueryExpressionParser.parseWhere(ExpressionRequest.single(webRequest, WHERE));
    }
}
