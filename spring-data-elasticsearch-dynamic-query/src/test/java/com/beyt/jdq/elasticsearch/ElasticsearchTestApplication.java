package com.beyt.jdq.elasticsearch;

import com.beyt.jdq.core.annotation.EnableDynamicQueryArgumentResolvers;
import com.beyt.jdq.elasticsearch.annotation.EnableElasticsearchDynamicQuery;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Test application for Elasticsearch dynamic query tests.
 * Excludes JPA auto-configuration since we're using Elasticsearch.
 */
@SpringBootApplication
@EnableElasticsearchDynamicQuery
@EnableDynamicQueryArgumentResolvers
public class ElasticsearchTestApplication {

    public static void main(String[] args) {
        SpringApplication.run(ElasticsearchTestApplication.class, args);
    }
}

