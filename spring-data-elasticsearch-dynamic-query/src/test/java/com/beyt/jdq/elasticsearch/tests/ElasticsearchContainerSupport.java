package com.beyt.jdq.elasticsearch.tests;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.elasticsearch.ElasticsearchContainer;

/**
 * Starts one Elasticsearch container for the whole test run and points Spring to it.
 * Docker has to be running. The container is shared by all test classes and removed when the test JVM exits.
 * <p>
 * The image version should follow the Elasticsearch client version managed by Spring Boot.
 */
public abstract class ElasticsearchContainerSupport {

    private static final ElasticsearchContainer ELASTICSEARCH =
            new ElasticsearchContainer("docker.elastic.co/elasticsearch/elasticsearch:9.5.6")
                    .withEnv("xpack.security.enabled", "false")
                    .withEnv("ES_JAVA_OPTS", "-Xms512m -Xmx512m");

    @DynamicPropertySource
    static void elasticsearchProperties(DynamicPropertyRegistry registry) {
        ELASTICSEARCH.start(); // does nothing when the container is already running
        registry.add("spring.elasticsearch.uris", () -> "http://" + ELASTICSEARCH.getHttpHostAddress());
    }
}
