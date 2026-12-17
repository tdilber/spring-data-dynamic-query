package com.beyt.jdq.jpa.query;

import com.beyt.jdq.core.helper.QueryHelper;
import com.beyt.jdq.core.model.Criteria;
import com.beyt.jdq.core.model.enums.CriteriaOperator;
import com.beyt.jdq.core.model.enums.JoinType;
import com.beyt.jdq.core.model.exception.*;
import com.beyt.jdq.core.util.SpecificationUtil;
import com.beyt.jdq.jpa.query.rule.aggregate.AggregateExpressionFactory;
import com.beyt.jdq.jpa.query.rule.aggregate.AggregateType;
import org.apache.commons.lang3.tuple.ImmutableTriple;
import org.apache.commons.lang3.tuple.Triple;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.util.Pair;

import jakarta.persistence.criteria.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Created by tdilber at 24-Aug-19
 */

public class DynamicSpecification<Entity> implements Specification<Entity> {

    protected List<Criteria> criteriaList;
    protected Map<Triple<From<?, ?>, String, JoinType>, Join<?, ?>> joinMap = new ConcurrentHashMap<>();
    protected RepositoryContext context;

    public DynamicSpecification(List<Criteria> criteriaList, RepositoryContext context) {
        this.criteriaList = criteriaList;
        this.joinMap = new ConcurrentHashMap<>();
        this.context = context;
    }

    public DynamicSpecification(List<Criteria> criteriaList, Map<Triple<From<?, ?>, String, JoinType>, Join<?, ?>> joinMap, RepositoryContext context) {
        this.criteriaList = criteriaList;
        this.joinMap = joinMap;
        this.context = context;
    }

    @Override
    public Predicate toPredicate(Root<Entity> root, CriteriaQuery<?> query, CriteriaBuilder builder) {
        List<Predicate> predicateAndList = new ArrayList<>();
        List<Predicate> predicateOrList = new ArrayList<>();
        for (int i = 0; i < criteriaList.size(); i++) {
            if (criteriaList.get(i).getOperation() == CriteriaOperator.PARENTHES) {
                SpecificationUtil.checkHasFirstValue(criteriaList.get(i));
                try {
                    predicateAndList.add(createNested((List<Criteria>) (criteriaList.get(i).getValues().get(0))).toPredicate(root, query, builder));
                } catch (Exception e) {
                    throw new DynamicQueryNoAvailableParenthesesOperationUsageException(
                            "There is No Available Paranthes Operation Usage in Criteria Key: " + criteriaList.get(i).getKey());
                }
            } else if (criteriaList.get(i).getOperation() == CriteriaOperator.OR) {
                if (i == 0 || i + 1 == criteriaList.size()) {
                    throw new DynamicQueryNoAvailableOrOperationUsageException(
                            "There is No Available OR Operation Usage in Criteria Key: " + criteriaList.get(i).getKey());
                }

                predicateOrList.add(builder.and(predicateAndList.toArray(new Predicate[0])));
                predicateAndList.clear();
            } else {
                predicateAndList.add(getPredicate(root, builder, criteriaList.get(i)));
            }
        }

        predicateOrList.add(builder.and(predicateAndList.toArray(new Predicate[0])));

        return builder.or(predicateOrList.toArray(new Predicate[0]));
    }

    /**
     * Creates the specification used for the criteria inside a PARENTHES criteria. It shares the join cache
     * with this specification so the same join path is never joined twice.
     */
    protected DynamicSpecification<Entity> createNested(List<Criteria> nestedCriteriaList) {
        return new DynamicSpecification<>(nestedCriteriaList, joinMap, context);
    }

    protected Predicate getPredicate(Root<Entity> root, CriteriaBuilder builder, Criteria criteria) {
        if (AggregateType.isAggregate(criteria.getKey())) {
            throw new DynamicQueryIllegalArgumentException("Aggregate functions are not allowed in WHERE criteria, use HAVING instead. Criteria Key: " + criteria.getKey());
        }
        From<?, ?> localFrom = createLocalFrom(root, criteria.getKey());
        return addPredicate(localFrom, builder, new Criteria(QueryHelper.getFieldName(criteria.getKey()), criteria.getOperation(), criteria.getValues().toArray(new Object[0])));
    }

    public From<?, ?> createLocalFrom(Root<?> root, String key) {
        From<?, ?> localFrom = root;
        List<Pair<String, JoinType>> fieldJoins = QueryHelper.getFieldJoins(key);

        for (Pair<String, JoinType> fieldJoin : fieldJoins) {
            localFrom = getJoin(localFrom, fieldJoin.getFirst(), fieldJoin.getSecond());
        }

        return localFrom;
    }

    /**
     * Resolves a field path to a criteria expression. Plain paths (for example {@code user.name}) resolve to
     * the attribute, joining when needed. Paths with an aggregate prefix (for example {@code [Sum]orders.total})
     * resolve to the aggregate function applied on the attribute. {@code [Count]} and {@code [Count]*} count rows.
     *
     * @param root      query root
     * @param builder   criteria builder
     * @param fieldPath field path with optional aggregate prefix
     * @return the expression for the field path
     */
    public Expression<?> createExpression(Root<?> root, CriteriaBuilder builder, String fieldPath) {
        if (!AggregateType.isAggregate(fieldPath)) {
            return createLocalFrom(root, fieldPath).get(QueryHelper.getFieldName(fieldPath));
        }

        AggregateType aggregateType;
        try {
            aggregateType = AggregateType.parse(fieldPath);
        } catch (IllegalArgumentException e) {
            throw new DynamicQueryIllegalArgumentException(e.getMessage(), e);
        }
        String actualFieldPath = AggregateType.extractFieldPath(fieldPath);

        if (actualFieldPath.isEmpty() || actualFieldPath.equals("*")) {
            if (aggregateType != AggregateType.COUNT) {
                throw new DynamicQueryIllegalArgumentException("Only [Count] can be used without a field. Field: " + fieldPath);
            }
            return builder.count(root);
        }

        Expression<?> fieldExpression = createLocalFrom(root, actualFieldPath).get(QueryHelper.getFieldName(actualFieldPath));
        return AggregateExpressionFactory.getExpression(aggregateType).generate(builder, fieldExpression);
    }

    protected Predicate addPredicate(Path<?> root, CriteriaBuilder builder, Criteria criteria) {
        if (!criteria.getOperation().equals(CriteriaOperator.SPECIFIED)) {
            try {
                criteria.setValues(deserialize(root.get(criteria.getKey()).getJavaType(), criteria.getValues()));
            } catch (Exception e) {
                throw new DynamicQueryNoAvailableEnumException("There is a "
                        + root.get(criteria.getKey()).getJavaType().getSimpleName() + "  Problem in Criteria Key: "
                        + criteria.getKey(), e);
            }
        }

        if (DynamicQueryManager.specificationRuleMap.containsKey(criteria.getOperation())) {
            return DynamicQueryManager.specificationRuleMap
                    .get(criteria.getOperation()).generatePredicate(root, builder, criteria);
        } else {
            throw new DynamicQueryNoAvailableOperationException("There is No Available Operation in Criteria Key: "
                    + criteria.getKey());
        }
    }

    protected Join<?, ?> getJoin(From<?, ?> from, String key, JoinType joinType) {
        Triple<From<?, ?>, String, JoinType> joinMapKey = new ImmutableTriple<>(from, key, joinType);
        if (joinMap.containsKey(joinMapKey)) {
            return joinMap.get(joinMapKey);
        }
        Join<?, ?> join = from.join(key, joinType.getJoinType());
        joinMap.put(joinMapKey, join);
        return join;
    }

    protected List<Object> deserialize(Class<?> clazz, List<Object> objects) throws Exception {
        List<Object> result = new ArrayList<>();
        for (Object object : objects) {
            Object deserialized = null;
            try {
                deserialized = context.getDeserializer().deserialize(object.toString(), clazz);
            } catch (Exception e) {
                throw new DynamicQueryValueSerializeException("There is a "
                        + clazz.getSimpleName() + " Deserialization Problem in Criteria Value: "
                        + object.toString());
            }
            result.add(deserialized);
        }
        return result;
    }
}
