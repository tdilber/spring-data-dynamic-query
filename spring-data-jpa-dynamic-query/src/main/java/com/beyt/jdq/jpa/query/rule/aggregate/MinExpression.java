package com.beyt.jdq.jpa.query.rule.aggregate;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;

/**
 * MIN aggregate expression
 * Finds the minimum value. Works for numeric fields and for any other comparable field (String, dates, ...).
 */
public class MinExpression implements IAggregateExpression {

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public Expression<?> generate(CriteriaBuilder builder, Expression<?> expression) {
        Class<?> javaType = expression.getJavaType();
        if (javaType != null && (Number.class.isAssignableFrom(javaType) || javaType.isPrimitive())) {
            return builder.min((Expression<Number>) expression);
        }
        // JPA requires greatest/least for non numeric comparables (String, Date, Instant, ...)
        return builder.least((Expression<Comparable>) expression);
    }

    @Override
    public AggregateType getType() {
        return AggregateType.MIN;
    }
}
