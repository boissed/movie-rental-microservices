package com.example.common.config.pagination;

import com.example.common.config.properties.PaginationProperties;
import org.jspecify.annotations.NonNull;
import org.springframework.core.MethodParameter;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.ModelAndViewContainer;

public class ValidatingPageableResolver extends PageableHandlerMethodArgumentResolver {

    private final PaginationProperties paginationProperties;

    public ValidatingPageableResolver(PaginationProperties paginationProperties) {
        this.paginationProperties = paginationProperties;
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return Pageable.class.equals(parameter.getParameterType());
    }

    @Override
    public Pageable resolveArgument(@NonNull MethodParameter methodParameter,
                                    ModelAndViewContainer mavContainer,
                                    NativeWebRequest webRequest,
                                    WebDataBinderFactory binderFactory) {

        // Validate page parameter if present
        String pageParam = webRequest.getParameter(getPageParameterName());
        if (pageParam != null) {
            try {
                int requestedPage = Integer.parseInt(pageParam);
                if (requestedPage < 1) {
                    throw new IllegalArgumentException("Page must be at least 1");
                }
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Page must be a valid number");
            }
        }

        // Validate size parameter if present
        String sizeParam = webRequest.getParameter(getSizeParameterName());
        if (sizeParam != null) {
            try {
                int requestedSize = Integer.parseInt(sizeParam);

                if (requestedSize < paginationProperties.getMinPageSize()) {
                    throw new IllegalArgumentException(
                            String.format("Size must be at least %d", paginationProperties.getMinPageSize())
                    );
                }

                if (requestedSize > paginationProperties.getMaxPageSize()) {
                    throw new IllegalArgumentException(
                            String.format("Size must not exceed %d", paginationProperties.getMaxPageSize())
                    );
                }
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Size must be a valid number");
            }
        }

        return super.resolveArgument(methodParameter, mavContainer, webRequest, binderFactory);
    }
}