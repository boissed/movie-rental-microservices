package com.example.apigateway.dto;

import java.util.List;

public record LoginResponse(
        String token,
        String tokenType,
        String username,
        List<String> roles
) {
    // Convenience constructor defaulting tokenType to "Bearer"
    public LoginResponse(String token, String username, List<String> roles) {
        this(token, "Bearer", username, roles);
    }
}