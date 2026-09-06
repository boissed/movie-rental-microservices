package com.example.common.config.openapi;

import com.example.common.config.properties.OpenApiProperties;
import com.example.common.config.properties.PaginationProperties;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Schema;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import java.math.BigDecimal;

@AutoConfiguration
@ConditionalOnClass(OpenAPI.class)
@EnableConfigurationProperties({OpenApiProperties.class, PaginationProperties.class})
@RequiredArgsConstructor
public class OpenApiConfiguration {

    private final OpenApiProperties openApiProperties;
    private final PaginationProperties paginationProperties;

    @Bean
    @ConditionalOnMissingBean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title(openApiProperties.getTitle())
                        .version(openApiProperties.getVersion())
                        .description(openApiProperties.getDescription()));
    }

    @Bean
    @ConditionalOnMissingBean(name = "customPageableOpenApiCustomizer")
    public OpenApiCustomizer customPageableOpenApiCustomizer() {
        return openApi -> openApi.getPaths().values().forEach(pathItem ->
                pathItem.readOperations().forEach(operation -> {
                    if (operation.getParameters() != null) {
                        operation.getParameters().forEach(parameter -> {
                            if ("page".equals(parameter.getName())) {
                                Schema<?> schema = parameter.getSchema();
                                if (schema != null) {
                                    schema.setMinimum(BigDecimal.valueOf(1));
                                    schema.setExclusiveMinimum(false);
                                    schema.setDefault(1);
                                    parameter.setDescription("Page number (1-based, minimum: 1)");
                                }
                            } else if ("size".equals(parameter.getName())) {
                                Schema<?> schema = parameter.getSchema();
                                if (schema != null) {
                                    schema.setMinimum(BigDecimal.valueOf(paginationProperties.getMinPageSize()));
                                    schema.setExclusiveMinimum(false);
                                    schema.setMaximum(BigDecimal.valueOf(paginationProperties.getMaxPageSize()));
                                    schema.setDefault(paginationProperties.getDefaultPageSize());
                                    parameter.setDescription(String.format("Number of items per page (min: %d, max: %d)",
                                            paginationProperties.getMinPageSize(),
                                            paginationProperties.getMaxPageSize()));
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
