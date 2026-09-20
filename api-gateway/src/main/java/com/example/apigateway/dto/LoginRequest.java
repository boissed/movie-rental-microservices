package com.example.apigateway.dto;

public record LoginRequest(
        String username,
        String password
) {}
