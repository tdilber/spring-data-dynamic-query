package com.beyt.jdq.jpa.query.rule.aggregate;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;

/**
 * COUNT DISTINCT aggregate expression
 * Counts the number of unique results
 */
public class CountDistinctExpression implements IAggregateExpression {
    
    @Override
    public Expression<?> generate(CriteriaBuilder builder, Expression<?> expression) {
        return builder.countDistinct(expression);
    }
    
    @Override
    public AggregateType getType() {
        return AggregateType.COUNT_DISTINCT;
    }
}

