package com.beyt.jdq.jpa.query.rule.aggregate;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;

/**
 * SUM aggregate expression
 * Calculates the sum of a numeric field.
 * <p>
 * The result type follows SQL semantics instead of the argument type: integral fields (byte, short, int) are
 * summed as {@link Long} and float fields as {@link Double}, so sums do not overflow or lose precision.
 * Long, Double, BigInteger and BigDecimal fields keep their own type.
 */
public class SumExpression implements IAggregateExpression {

    @Override
    @SuppressWarnings("unchecked")
    public Expression<?> generate(CriteriaBuilder builder, Expression<?> expression) {
        Class<?> javaType = expression.getJavaType();
        if (isAnyOf(javaType, Integer.class, int.class, Short.class, short.class, Byte.class, byte.class)) {
            return builder.sumAsLong((Expression<Integer>) expression);
        }
        if (isAnyOf(javaType, Float.class, float.class)) {
            return builder.sumAsDouble((Expression<Float>) expression);
        }
        return builder.sum((Expression<Number>) expression);
    }

    private static boolean isAnyOf(Class<?> javaType, Class<?>... candidates) {
        for (Class<?> candidate : candidates) {
            if (candidate.equals(javaType)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public AggregateType getType() {
        return AggregateType.SUM;
    }
}
