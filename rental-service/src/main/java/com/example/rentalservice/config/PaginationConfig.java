package com.example.rentalservice.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "app.pagination")
@Getter
@Setter
public class PaginationConfig {
    private int minPageSize = 1;
    private int maxPageSize = 100;
    private int defaultPageSize = 20;
}