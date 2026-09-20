package com.example.apigateway.dto;

public record ErrorResponse(
        String error,
        int status
) {}
