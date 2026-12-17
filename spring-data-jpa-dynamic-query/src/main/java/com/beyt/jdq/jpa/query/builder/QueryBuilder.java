package com.beyt.jdq.jpa.query.builder;

import com.beyt.jdq.core.model.builder.BaseQueryBuilder;
import com.beyt.jdq.jpa.repository.JpaDynamicQueryRepository;
import org.springframework.data.domain.Page;

import java.util.List;

/**
 * Fluent query builder for JPA dynamic queries. The builder stages (select, distinct, where, groupBy, having,
 * orderBy, page) live in {@link BaseQueryBuilder}; this class only executes the built query.
 *
 * @param <T>  the domain type the builder operates on
 * @param <ID> the type of the id of the entity
 */
public class QueryBuilder<T, ID> extends BaseQueryBuilder<T, ID> {
    protected final JpaDynamicQueryRepository<T, ID> jpaDynamicQueryRepository;

    public QueryBuilder(JpaDynamicQueryRepository<T, ID> jpaDynamicQueryRepository) {
        this.jpaDynamicQueryRepository = jpaDynamicQueryRepository;
    }

    @Override
    public List<T> getResult() {
        return jpaDynamicQueryRepository.findAll(dynamicQuery);
    }

    @Override
    public <ResultValue> List<ResultValue> getResult(Class<ResultValue> resultValueClass) {
        return jpaDynamicQueryRepository.findAll(dynamicQuery, resultValueClass);
    }

    @Override
    public Page<T> getResultAsPage() {
        return jpaDynamicQueryRepository.findAllAsPage(dynamicQuery);
    }

    @Override
    public <ResultValue> Page<ResultValue> getResultAsPage(Class<ResultValue> resultValueClass) {
        return jpaDynamicQueryRepository.findAllAsPage(dynamicQuery, resultValueClass);
    }
}
