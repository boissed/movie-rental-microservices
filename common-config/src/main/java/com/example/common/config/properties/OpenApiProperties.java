package com.example.common.config.properties;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "app.openapi")
public class OpenApiProperties {

    private String title = "API Documentation";
    private String version = "1.0";
    private String description = "RESTful API Documentation";
}
