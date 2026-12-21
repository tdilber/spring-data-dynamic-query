package com.beyt.jdq.core.resolver.expression;

import com.beyt.jdq.core.model.enums.ArgumentResolverStyle;
import com.beyt.jdq.core.model.exception.DynamicQueryExpressionException;
import org.springframework.web.context.request.NativeWebRequest;

/**
 * Shared request handling of the expression style resolvers.
 */
final class ExpressionRequest {

    private ExpressionRequest() {
    }

    /**
     * Decides which style a request is read with.
     *
     * @param style            the configured style, {@link ArgumentResolverStyle#EXPRESSION} or {@link ArgumentResolverStyle#BOTH}
     * @param expressionNames  parameters that only exist in the expression style
     * @param indexedNames     parameters that only exist in the indexed style
     * @return true when the request has to be handed to the indexed style resolver
     */
    static boolean isIndexedRequest(NativeWebRequest request, ArgumentResolverStyle style, String[] expressionNames, String[] indexedNames) {
        String indexed = firstPresent(request, indexedNames);
        String expression = firstPresent(request, expressionNames);

        if (style == ArgumentResolverStyle.BOTH) {
            if (indexed != null && expression != null) {
                throw new DynamicQueryExpressionException(expression, -1,
                        "can not be combined with the indexed parameter '" + indexed + "', use one style per request");
            }
            // Without any expression parameter the request is handled exactly as before
            return expression == null;
        }

        if (indexed != null) {
            throw new DynamicQueryExpressionException(indexed, -1,
                    "indexed parameters are not accepted, use " + String.join(" / ", expressionNames));
        }
        return false;
    }

    /**
     * @return the value of a parameter that may be given only once, null when it is absent
     */
    static String single(NativeWebRequest request, String name) {
        String[] values = request.getParameterValues(name);
        if (values == null || values.length == 0) {
            return null;
        }
        if (values.length > 1) {
            throw new DynamicQueryExpressionException(name, -1, "the parameter is given more than once");
        }
        return values[0];
    }

    static int number(String name, String value, int minimum) {
        int number;
        try {
            number = Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            throw new DynamicQueryExpressionException(name, -1, "'" + value + "' is not a number");
        }
        if (number < minimum) {
            throw new DynamicQueryExpressionException(name, -1, "must be " + minimum + " or greater");
        }
        return number;
    }

    private static String firstPresent(NativeWebRequest request, String[] names) {
        for (String name : names) {
            if (request.getParameterValues(name) != null) {
                return name;
            }
        }
        return null;
    }
}
