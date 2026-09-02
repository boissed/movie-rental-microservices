package com.example.rentalservice.config;

import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Setter
@Getter
@Configuration
@ConfigurationProperties(prefix = "app.pagination")
public class PaginationConfig {

    // Getters and setters (required for Spring Boot to inject values)
    // Default values (fallbacks if not specified in application.properties)
    private int minPageSize = 1;
    private int maxPageSize = 100;
    private int defaultPageSize = 20;

    @PostConstruct
    public void validate() {
        if (minPageSize < 1) {
            throw new IllegalArgumentException("minPageSize must be at least 1");
        }
        if (maxPageSize < minPageSize) {
            throw new IllegalArgumentException("maxPageSize must be >= minPageSize");
        }
        if (defaultPageSize < minPageSize || defaultPageSize > maxPageSize) {
            throw new IllegalArgumentException(
                    String.format("defaultPageSize (%d) must be between minPageSize (%d) and maxPageSize (%d)",
                            defaultPageSize, minPageSize, maxPageSize));
        }
    }
}