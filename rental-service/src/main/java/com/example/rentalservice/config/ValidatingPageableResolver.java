package com.example.rentalservice.config;

import org.springframework.core.MethodParameter;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

public class ValidatingPageableResolver implements HandlerMethodArgumentResolver {

    private final PaginationConfig paginationConfig;

    public ValidatingPageableResolver(PaginationConfig paginationConfig) {
        this.paginationConfig = paginationConfig;
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return Pageable.class.equals(parameter.getParameterType());
    }

    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                  NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        String pageParam = webRequest.getParameter("page");
        String sizeParam = webRequest.getParameter("size");
        String sortParam = webRequest.getParameter("sort");

        // Parse page (1-based from user, convert to 0-based for Spring)
        int page = parsePageNumber(pageParam);

        // Parse size with validation
        int size = parseAndValidateSize(sizeParam);

        // Parse sort
        Sort sort = parseSort(sortParam);

        return PageRequest.of(page, size, sort);
    }

    private int parsePageNumber(String pageParam) {
        if (pageParam == null || pageParam.trim().isEmpty()) {
            return 0;  // Default to first page (0-based)
        }

        try {
            int page = Integer.parseInt(pageParam);
            if (page < 1) {
                throw new IllegalArgumentException("Page number must be at least 1");
            }
            return page - 1;  // Convert to 0-based
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid page number: " + pageParam);
        }
    }

    private int parseAndValidateSize(String sizeParam) {
        int size = paginationConfig.getDefaultPageSize();

        if (sizeParam != null && !sizeParam.trim().isEmpty()) {
            try {
                size = Integer.parseInt(sizeParam);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Invalid page size: " + sizeParam);
            }
        }

        // Validate against min/max
        if (size < paginationConfig.getMinPageSize()) {
            throw new IllegalArgumentException(
                    "Size must be at least " + paginationConfig.getMinPageSize());
        }
        if (size > paginationConfig.getMaxPageSize()) {
            throw new IllegalArgumentException(
                    "Size must not exceed " + paginationConfig.getMaxPageSize());
        }

        return size;
    }

    private Sort parseSort(String sortParam) {
        if (sortParam == null || sortParam.trim().isEmpty()) {
            return Sort.unsorted();
        }

        String[] parts = sortParam.split(",");
        String property = parts[0].trim();
        Sort.Direction direction = Sort.Direction.ASC;

        if (parts.length > 1) {
            String directionStr = parts[1].trim().toUpperCase();
            direction = directionStr.equals("DESC") ? Sort.Direction.DESC : Sort.Direction.ASC;
        }

        return Sort.by(direction, property);
    }
}
