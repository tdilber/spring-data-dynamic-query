package com.beyt.jdq.core.resolver.expression;

import com.beyt.jdq.core.model.DynamicQuery;
import com.beyt.jdq.core.model.exception.DynamicQueryExpressionException;
import com.beyt.jdq.core.resolver.DynamicQueryArgumentResolver;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * Reads a {@link DynamicQuery} controller parameter from the expression style request parameters:
 * <pre>
 * where=name:contains:Ali;age:ge:18      see {@link QueryExpressionParser}
 * select=id,name,user.address.city:city
 * sort=-age,name
 * page=0&amp;size=20                         page is only used together with size, it starts at 0
 * distinct                               or distinct=true / distinct=false
 * </pre>
 */
public class ExpressionDynamicQueryArgumentResolver implements HandlerMethodArgumentResolver {

    private static final String WHERE = "where";
    private static final String SELECT = "select";
    private static final String SORT = "sort";
    private static final String PAGE = "page";
    private static final String SIZE = "size";
    private static final String DISTINCT = "distinct";

    private static final String[] EXPRESSION_PARAMETERS = {WHERE, SELECT, SORT, SIZE};
    private static final String[] INDEXED_PARAMETERS = {"key0", "operation0", "values0", "select0", "selectAs0", "orderBy0", "orderByDirection0", "pageSize"};

    private final ArgumentResolverSettings settings;
    private final DynamicQueryArgumentResolver indexedResolver;

    public ExpressionDynamicQueryArgumentResolver(ArgumentResolverSettings settings, DynamicQueryArgumentResolver indexedResolver) {
        this.settings = settings;
        this.indexedResolver = indexedResolver;
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return DynamicQuery.class.equals(parameter.getParameterType());
    }

    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer, NativeWebRequest webRequest, WebDataBinderFactory binderFactory) throws Exception {
        if (ExpressionRequest.isIndexedRequest(webRequest, settings.getStyle(), EXPRESSION_PARAMETERS, INDEXED_PARAMETERS)) {
            return indexedResolver.resolveArgument(parameter, mavContainer, webRequest, binderFactory);
        }

        DynamicQuery query = new DynamicQuery();
        query.setWhere(QueryExpressionParser.parseWhere(ExpressionRequest.single(webRequest, WHERE)));
        query.getSelect().addAll(QueryExpressionParser.parseSelect(ExpressionRequest.single(webRequest, SELECT)));
        query.getOrderBy().addAll(QueryExpressionParser.parseSort(ExpressionRequest.single(webRequest, SORT)));

        String size = ExpressionRequest.single(webRequest, SIZE);
        if (size != null) {
            String page = ExpressionRequest.single(webRequest, PAGE);
            query.setPageSize(ExpressionRequest.number(SIZE, size, 1));
            query.setPageNumber(page == null || page.isBlank() ? 0 : ExpressionRequest.number(PAGE, page, 0));
        }

        query.setDistinct(readDistinct(ExpressionRequest.single(webRequest, DISTINCT)));
        return query;
    }

    private static boolean readDistinct(String distinct) {
        if (distinct == null || distinct.equalsIgnoreCase("false")) {
            return false;
        }
        if (distinct.isEmpty() || distinct.equalsIgnoreCase("true")) {
            return true;
        }
        throw new DynamicQueryExpressionException(DISTINCT, -1, "'" + distinct + "' is not true or false");
    }
}
