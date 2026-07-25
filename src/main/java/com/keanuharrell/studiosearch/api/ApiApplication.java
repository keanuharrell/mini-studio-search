package com.keanuharrell.studiosearch.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Separate entry point from Main - Main is the plain-Java CLI demo,
 * this is the Spring Boot REST API + browser UI backed by the exact same
 * StudioSearchEngine.
 */
@SpringBootApplication
public class ApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiApplication.class, args);
    }
}
