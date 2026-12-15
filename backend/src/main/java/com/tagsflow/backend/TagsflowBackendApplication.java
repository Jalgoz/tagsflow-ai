package com.tagsflow.backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Main entry point for the TagsFlow AI modular monolith backend.
 */
@SpringBootApplication
public class TagsflowBackendApplication {

    /**
     * Starts the Spring Boot application context.
     */
    public static void main(String[] args) {
        SpringApplication.run(TagsflowBackendApplication.class, args);
    }
}
