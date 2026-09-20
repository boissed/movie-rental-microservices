package com.example.apigateway.controller;

import com.example.apigateway.dto.LoginRequest;
import com.example.apigateway.security.JwtUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.util.List;

import static org.mockito.Mockito.*;

@WebFluxTest(controllers = AuthController.class)
@TestPropertySource(properties = {
        "auth.admin.username=admin",
        "auth.admin.password=adminpassword",
        "jwt.secret=404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970",
        "jwt.expiration-ms=86400000"
})
class AuthControllerTest {

    @Autowired
    private WebTestClient webTestClient;

    @MockitoBean
    private JwtUtil jwtUtil;

    // ========== POST /api/auth/login Tests ==========

    @Test
    void login_WithValidCredentials_Returns200AndToken() {
        // Arrange
        LoginRequest request = new LoginRequest("admin", "adminpassword");
        when(jwtUtil.generateToken("admin", List.of("ROLE_ADMIN"))).thenReturn("mocked.jwt.token");

        // Act & Assert
        webTestClient.post()
                .uri("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(request)
                .exchange()
                .expectStatus().isOk()
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBody()
                .jsonPath("$.token").isEqualTo("mocked.jwt.token")
                .jsonPath("$.tokenType").isEqualTo("Bearer")
                .jsonPath("$.username").isEqualTo("admin")
                .jsonPath("$.roles[0]").isEqualTo("ROLE_ADMIN");

        verify(jwtUtil).generateToken("admin", List.of("ROLE_ADMIN"));
    }

    @Test
    void login_WithInvalidCredentials_Returns401Unauthorized() {
        // Arrange
        LoginRequest request = new LoginRequest("admin", "wrongpassword");

        // Act & Assert
        webTestClient.post()
                .uri("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(request)
                .exchange()
                .expectStatus().isUnauthorized()
                .expectBody()
                .jsonPath("$.error").isEqualTo("Invalid credentials")
                .jsonPath("$.status").isEqualTo(401);

        verifyNoInteractions(jwtUtil);
    }

    // ========== POST /api/auth/logout Tests ==========

    @Test
    void logout_WithValidBearerToken_Returns200Ok() {
        // Arrange
        String token = "valid.jwt.token";
        when(jwtUtil.validateToken(token)).thenReturn(true);

        // Act & Assert
        webTestClient.post()
                .uri("/api/auth/logout")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.message").isEqualTo("Logged out successfully");

        verify(jwtUtil).validateToken(token);
    }

    @Test
    void logout_WithoutAuthorizationHeader_Returns401Unauthorized() {
        // Act & Assert
        webTestClient.post()
                .uri("/api/auth/logout")
                .exchange()
                .expectStatus().isUnauthorized()
                .expectBody()
                .jsonPath("$.error").isEqualTo("Missing or invalid Authorization header")
                .jsonPath("$.status").isEqualTo(401);

        verifyNoInteractions(jwtUtil);
    }

    @Test
    void logout_WithInvalidBearerToken_Returns401Unauthorized() {
        // Arrange
        String token = "invalid.jwt.token";
        when(jwtUtil.validateToken(token)).thenReturn(false);

        // Act & Assert
        webTestClient.post()
                .uri("/api/auth/logout")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .exchange()
                .expectStatus().isUnauthorized()
                .expectBody()
                .jsonPath("$.error").isEqualTo("Invalid or expired token")
                .jsonPath("$.status").isEqualTo(401);

        verify(jwtUtil).validateToken(token);
    }
}