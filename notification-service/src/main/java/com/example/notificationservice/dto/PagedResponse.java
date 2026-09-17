package com.example.notificationservice.dto;

import java.util.List;

public record PagedResponse<T>(
        List<T> data,
        PaginationMetadata pagination
) {
    public record PaginationMetadata(
            int page,
            int size,
            long total,
            int totalPages
    ) {}
}