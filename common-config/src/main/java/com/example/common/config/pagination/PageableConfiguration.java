package com.example.common.config.pagination;

import com.example.common.config.properties.PaginationProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass(WebMvcConfigurer.class)
@EnableConfigurationProperties(PaginationProperties.class)
@RequiredArgsConstructor
public class PageableConfiguration implements WebMvcConfigurer {

    private final PaginationProperties paginationProperties;

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        ValidatingPageableResolver resolver = new ValidatingPageableResolver(paginationProperties);
        resolver.setOneIndexedParameters(true);
        resolver.setMaxPageSize(paginationProperties.getMaxPageSize());

        Sort.Direction direction = "DESC".equalsIgnoreCase(paginationProperties.getDefaultSortDirection())
                ? Sort.Direction.DESC
                : Sort.Direction.ASC;

        resolver.setFallbackPageable(PageRequest.of(
                0,
                paginationProperties.getDefaultPageSize(),
                Sort.by(direction, paginationProperties.getDefaultSortProperty())
        ));

        resolvers.add(resolver);
    }
}
