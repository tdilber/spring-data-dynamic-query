package com.beyt.jdq.core.model.builder.interfaces;

import com.beyt.jdq.core.model.Criteria;

/**
 * Builder stage reached after {@code groupBy(...)}: groups can be filtered with HAVING, then ordered, paged or executed.
 *
 * @param <T>  the domain type the builder operates on
 * @param <ID> the type of the id of the entity
 */
public interface HavingOrderByPage<T, ID> extends OrderByPage<T, ID> {
    /**
     * Adds HAVING criteria. Keys may use an aggregate prefix, for example {@code [Count]id} or {@code [Sum]orders.total}.
     *
     * @param criteria having criteria (OR and parentheses are supported like in where)
     * @return the next builder stage
     */
    OrderByPage<T, ID> having(Criteria... criteria);
}
