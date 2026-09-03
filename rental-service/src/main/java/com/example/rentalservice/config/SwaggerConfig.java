package com.example.rentalservice.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Schema;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;

@Configuration
public class SwaggerConfig {

    private final PaginationConfig paginationConfig;

    public SwaggerConfig(PaginationConfig paginationConfig) {
        this.paginationConfig = paginationConfig;
    }

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Rental Service API")
                        .version("1.0")
                        .description("RESTful API for managing rentals and customer transactions"));
    }

    @Bean
    public OpenApiCustomizer customPageableOpenApiCustomizer() {
        return openApi -> openApi.getPaths().values().forEach(pathItem ->
                pathItem.readOperations().forEach(operation -> {
                    if (operation.getParameters() != null) {
                        operation.getParameters().forEach(parameter -> {
                            if ("page".equals(parameter.getName())) {
                                Schema<?> schema = parameter.getSchema();
                                if (schema != null) {
                                    schema.setMinimum(BigDecimal.valueOf(1));
                                    schema.setExclusiveMinimum(false);  // Inclusive minimum (>= 1)
                                    schema.setDefault(1);
                                    parameter.setDescription("Page number (1-based, minimum: 1)");
                                }
                            } else if ("size".equals(parameter.getName())) {
                                Schema<?> schema = parameter.getSchema();
                                if (schema != null) {
                                    schema.setMinimum(BigDecimal.valueOf(paginationConfig.getMinPageSize()));
                                    schema.setExclusiveMinimum(false);  // Inclusive minimum (>= min)
                                    schema.setMaximum(BigDecimal.valueOf(paginationConfig.getMaxPageSize()));
                                    schema.setDefault(paginationConfig.getDefaultPageSize());
                                    parameter.setDescription(String.format("Number of items per page (min: %d, max: %d)",
                                            paginationConfig.getMinPageSize(),
                                            paginationConfig.getMaxPageSize()));
                                }
                            } else if ("sort".equals(parameter.getName())) {
                                parameter.setDescription("Sorting criteria in the format: property(,asc|desc). Example: title,asc");
                            }
                        });
                    }
                })
        );
    }
}