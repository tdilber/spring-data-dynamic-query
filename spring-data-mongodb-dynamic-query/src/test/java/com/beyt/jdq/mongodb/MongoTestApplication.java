package com.beyt.jdq.mongodb;

import com.beyt.jdq.mongodb.annotation.EnableMongoDbDynamicQuery;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Test application for MongoDB dynamic query tests.
 * Excludes JPA auto-configuration since we're using MongoDB.
 */
@SpringBootApplication
@EnableMongoDbDynamicQuery
public class MongoTestApplication {

    public static void main(String[] args) {
        SpringApplication.run(MongoTestApplication.class, args);
    }
}

