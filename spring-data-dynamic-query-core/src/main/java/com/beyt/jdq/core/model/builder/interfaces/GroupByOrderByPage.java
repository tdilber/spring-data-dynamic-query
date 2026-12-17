package com.beyt.jdq.core.model.builder.interfaces;

/**
 * Builder stage reached after {@code where(...)}: the query can still be grouped, ordered, paged or executed.
 *
 * @param <T>  the domain type the builder operates on
 * @param <ID> the type of the id of the entity
 */
public interface GroupByOrderByPage<T, ID> extends OrderByPage<T, ID> {
    /**
     * Adds GROUP BY fields. Join syntax is the same as in select / where keys (for example {@code address.city}).
     *
     * @param fields field paths to group by
     * @return the next builder stage
     */
    HavingOrderByPage<T, ID> groupBy(String... fields);
}
