package com.beyt.jdq.mongodb.tests;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.mongodb.MongoDBContainer;

/**
 * Starts one MongoDB container for the whole test run and points Spring to it.
 * Docker has to be running. The container is shared by all test classes and removed when the test JVM exits.
 */
public abstract class MongoContainerSupport {

    private static final MongoDBContainer MONGO = new MongoDBContainer("mongo:8.0");

    @DynamicPropertySource
    static void mongoProperties(DynamicPropertyRegistry registry) {
        MONGO.start(); // does nothing when the container is already running
        registry.add("spring.mongodb.uri", () -> MONGO.getReplicaSetUrl("jdq-test"));
    }
}
