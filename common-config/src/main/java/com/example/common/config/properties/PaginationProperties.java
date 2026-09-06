package com.example.common.config.properties;

import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "app.pagination")
public class PaginationProperties {

    private int minPageSize = 1;
    private int maxPageSize = 100;
    private int defaultPageSize = 20;
    private String defaultSortProperty = "id"; // e.g. "filmId" or "rentalId"
    private String defaultSortDirection = "ASC";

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
