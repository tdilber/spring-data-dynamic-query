package com.beyt.jdq.mongodb.builder;

import com.beyt.jdq.core.model.builder.BaseQueryBuilder;
import com.beyt.jdq.mongodb.repository.MongoDynamicQueryRepository;
import org.springframework.data.domain.Page;

import java.util.List;

/**
 * MongoDB version of QueryBuilder.
 * Provides fluent API for building dynamic queries for MongoDB repositories. The builder stages live in
 * {@link BaseQueryBuilder}; this class only executes the built query.
 *
 * @param <T> the domain type the builder operates on
 * @param <ID> the type of the id of the entity
 */
public class MongoQueryBuilder<T, ID> extends BaseQueryBuilder<T, ID> {
    /** The MongoDB repository instance */
    protected final MongoDynamicQueryRepository<T, ID> mongoRepository;

    /**
     * Creates a new query builder.
     *
     * @param mongoRepository the MongoDB repository
     */
    public MongoQueryBuilder(MongoDynamicQueryRepository<T, ID> mongoRepository) {
        this.mongoRepository = mongoRepository;
    }

    @Override
    public List<T> getResult() {
        return mongoRepository.findAll(dynamicQuery);
    }

    @Override
    public <ResultValue> List<ResultValue> getResult(Class<ResultValue> resultValueClass) {
        return mongoRepository.findAll(dynamicQuery, resultValueClass);
    }

    @Override
    public Page<T> getResultAsPage() {
        return mongoRepository.findAllAsPage(dynamicQuery);
    }

    @Override
    public <ResultValue> Page<ResultValue> getResultAsPage(Class<ResultValue> resultValueClass) {
        return mongoRepository.findAllAsPage(dynamicQuery, resultValueClass);
    }
}
