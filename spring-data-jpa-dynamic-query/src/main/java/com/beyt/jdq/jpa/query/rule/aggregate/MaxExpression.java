package com.beyt.jdq.jpa.query.rule.aggregate;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;

/**
 * MAX aggregate expression
 * Finds the maximum value. Works for numeric fields and for any other comparable field (String, dates, ...).
 */
public class MaxExpression implements IAggregateExpression {

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public Expression<?> generate(CriteriaBuilder builder, Expression<?> expression) {
        Class<?> javaType = expression.getJavaType();
        if (javaType != null && (Number.class.isAssignableFrom(javaType) || javaType.isPrimitive())) {
            return builder.max((Expression<Number>) expression);
        }
        // JPA requires greatest/least for non numeric comparables (String, Date, Instant, ...)
        return builder.greatest((Expression<Comparable>) expression);
    }

    @Override
    public AggregateType getType() {
        return AggregateType.MAX;
    }
}
