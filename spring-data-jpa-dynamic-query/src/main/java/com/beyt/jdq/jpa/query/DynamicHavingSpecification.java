package com.beyt.jdq.jpa.query;

import com.beyt.jdq.core.model.Criteria;
import com.beyt.jdq.core.model.enums.CriteriaOperator;
import com.beyt.jdq.core.model.enums.JoinType;
import com.beyt.jdq.core.model.exception.DynamicQueryNoAvailableOperationException;
import com.beyt.jdq.core.model.exception.DynamicQueryNoAvailableValueException;
import com.beyt.jdq.core.model.exception.DynamicQueryValueSerializeException;
import com.beyt.jdq.core.util.SpecificationUtil;
import com.beyt.jdq.jpa.query.rule.aggregate.AggregateType;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.From;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.apache.commons.lang3.tuple.Triple;
import org.springframework.util.ClassUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Specification for the HAVING clause. It behaves like {@link DynamicSpecification} (AND, OR and PARENTHES work
 * the same way) and additionally accepts criteria keys with an aggregate prefix such as {@code [Count]id},
 * {@code [Sum]orders.total} or {@code [Avg]age}.
 * <p>
 * Supported operators for aggregate keys: EQUAL, NOT_EQUAL, GREATER_THAN, GREATER_THAN_OR_EQUAL, LESS_THAN,
 * LESS_THAN_OR_EQUAL and SPECIFIED. Values given as text are converted to the result type of the aggregate.
 */
public class DynamicHavingSpecification<Entity> extends DynamicSpecification<Entity> {

    public DynamicHavingSpecification(List<Criteria> criteriaList, Map<Triple<From<?, ?>, String, JoinType>, Join<?, ?>> joinMap, RepositoryContext context) {
        super(criteriaList, joinMap, context);
    }

    @Override
    protected DynamicSpecification<Entity> createNested(List<Criteria> nestedCriteriaList) {
        return new DynamicHavingSpecification<>(nestedCriteriaList, joinMap, context);
    }

    @Override
    protected Predicate getPredicate(Root<Entity> root, CriteriaBuilder builder, Criteria criteria) {
        if (!AggregateType.isAggregate(criteria.getKey())) {
            return super.getPredicate(root, builder, criteria);
        }

        return createAggregatePredicate(builder, createExpression(root, builder, criteria.getKey()), criteria);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    protected Predicate createAggregatePredicate(CriteriaBuilder builder, Expression<?> aggregate, Criteria criteria) {
        SpecificationUtil.checkHasFirstValue(criteria);
        CriteriaOperator operator = criteria.getOperation();

        if (operator == CriteriaOperator.SPECIFIED) {
            String specified = criteria.getValues().get(0).toString();
            if (!specified.equalsIgnoreCase("true") && !specified.equalsIgnoreCase("false")) {
                throw new DynamicQueryNoAvailableValueException("Specified rule first value must be true or false. But you send " + specified);
            }
            return specified.equalsIgnoreCase("true") ? builder.isNotNull(aggregate) : builder.isNull(aggregate);
        }

        List<Object> values = convertValues(aggregate.getJavaType(), criteria);
        Expression<Comparable> comparable = (Expression<Comparable>) aggregate;
        Comparable firstValue = values.get(0) instanceof Comparable ? (Comparable) values.get(0) : null;

        switch (operator) {
            case EQUAL: {
                Predicate[] predicates = new Predicate[values.size()];
                for (int i = 0; i < values.size(); i++) {
                    predicates[i] = builder.equal(aggregate, values.get(i));
                }
                return builder.or(predicates);
            }
            case NOT_EQUAL: {
                Predicate[] predicates = new Predicate[values.size()];
                for (int i = 0; i < values.size(); i++) {
                    predicates[i] = builder.notEqual(aggregate, values.get(i));
                }
                return builder.and(predicates);
            }
            case GREATER_THAN:
                return builder.greaterThan(comparable, requireComparable(firstValue, criteria));
            case GREATER_THAN_OR_EQUAL:
                return builder.greaterThanOrEqualTo(comparable, requireComparable(firstValue, criteria));
            case LESS_THAN:
                return builder.lessThan(comparable, requireComparable(firstValue, criteria));
            case LESS_THAN_OR_EQUAL:
                return builder.lessThanOrEqualTo(comparable, requireComparable(firstValue, criteria));
            default:
                throw new DynamicQueryNoAvailableOperationException("Operation " + operator
                        + " is not supported for aggregate HAVING criteria. Criteria Key: " + criteria.getKey());
        }
    }

    @SuppressWarnings("rawtypes")
    private static Comparable requireComparable(Comparable value, Criteria criteria) {
        if (value == null) {
            throw new DynamicQueryNoAvailableValueException("Aggregate HAVING criteria needs a comparable value. Criteria Key: " + criteria.getKey());
        }
        return value;
    }

    /**
     * Values that arrive as text (for example from request parameters) are converted to the result type of the
     * aggregate expression. Values that are already typed are passed as they are.
     */
    protected List<Object> convertValues(Class<?> aggregateType, Criteria criteria) {
        List<Object> result = new ArrayList<>();
        Class<?> targetType = aggregateType == null ? null : ClassUtils.resolvePrimitiveIfNecessary(aggregateType);

        for (Object value : criteria.getValues()) {
            if (value instanceof CharSequence && targetType != null && !CharSequence.class.isAssignableFrom(targetType)) {
                try {
                    result.add(context.getDeserializer().deserialize(value.toString(), targetType));
                } catch (Exception e) {
                    throw new DynamicQueryValueSerializeException("There is a " + targetType.getSimpleName()
                            + " Deserialization Problem in Criteria Value: " + value + " Criteria Key: " + criteria.getKey(), e);
                }
            } else {
                result.add(value);
            }
        }

        return result;
    }
}
