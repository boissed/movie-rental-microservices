package com.example.customerservice.dto;

import java.util.List;

public record PagedResponse<T>(
        List<T> data,
        PaginationMetadata pagination
) {
    public record PaginationMetadata(
            int page,          // 1-based page number (user-friendly)
            int size,          // Items per page
            long total,        // Total number of items
            int totalPages     // Total number of pages
    ) {}
}
