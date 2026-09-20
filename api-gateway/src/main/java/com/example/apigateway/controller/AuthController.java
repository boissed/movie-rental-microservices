package com.example.apigateway.controller;

import com.example.apigateway.dto.ErrorResponse;
import com.example.apigateway.dto.LoginRequest;
import com.example.apigateway.dto.LoginResponse;
import com.example.apigateway.security.JwtUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final JwtUtil jwtUtil;
    private final String adminUsername;
    private final String adminPassword;

    public AuthController(
            JwtUtil jwtUtil,
            @Value("${auth.admin.username}") String adminUsername,
            @Value("${auth.admin.password}") String adminPassword) {
        this.jwtUtil = jwtUtil;
        this.adminUsername = adminUsername;
        this.adminPassword = adminPassword;
    }

    @PostMapping("/login")
    public Mono<ResponseEntity<Object>> login(@RequestBody LoginRequest request) {
        if (adminUsername.equals(request.username()) && adminPassword.equals(request.password())) {
            List<String> roles = List.of("ROLE_ADMIN");
            String token = jwtUtil.generateToken(adminUsername, roles);
            return Mono.just(ResponseEntity.ok(new LoginResponse(token, adminUsername, roles)));
        }
        return Mono.just(ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(new ErrorResponse("Invalid credentials", HttpStatus.UNAUTHORIZED.value())));
    }

    @PostMapping("/logout")
    public Mono<ResponseEntity<Object>> logout(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return Mono.just(ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ErrorResponse("Missing or invalid Authorization header", HttpStatus.UNAUTHORIZED.value())));
        }

        String token = authHeader.substring(7);
        if (!jwtUtil.validateToken(token)) {
            return Mono.just(ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ErrorResponse("Invalid or expired token", HttpStatus.UNAUTHORIZED.value())));
        }

        return Mono.just(ResponseEntity.ok(Map.of("message", "Logged out successfully")));
    }
}
