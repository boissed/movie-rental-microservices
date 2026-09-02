package com.example.rentalservice.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

@Configuration
@EnableConfigurationProperties(PaginationConfig.class)
public class PageableConfiguration implements WebMvcConfigurer {

    private final PaginationConfig paginationConfig;

    public PageableConfiguration(PaginationConfig paginationConfig) {
        this.paginationConfig = paginationConfig;
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        ValidatingPageableResolver resolver = new ValidatingPageableResolver(paginationConfig);
        resolver.setOneIndexedParameters(true);
        resolver.setMaxPageSize(paginationConfig.getMaxPageSize());
        resolver.setFallbackPageable(PageRequest.of(
                0,
                paginationConfig.getDefaultPageSize(),
                Sort.by("rentalId").ascending()
        ));

        resolvers.add(resolver);
    }
}