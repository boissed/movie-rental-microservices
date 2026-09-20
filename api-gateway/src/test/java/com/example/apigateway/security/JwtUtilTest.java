package com.example.apigateway.security;

import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class JwtUtilTest {

    private static final String SECRET = "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970";
    private static final long EXPIRATION_MS = 3600000; // 1 hour

    private JwtUtil jwtUtil;

    @BeforeEach
    void setUp() {
        jwtUtil = new JwtUtil(SECRET, EXPIRATION_MS);
    }

    @Test
    void generateToken_AndValidateToken_Success() {
        // Arrange
        String username = "admin";
        List<String> roles = List.of("ROLE_ADMIN");

        // Act
        String token = jwtUtil.generateToken(username, roles);

        // Assert
        assertNotNull(token);
        assertTrue(jwtUtil.validateToken(token));

        Claims claims = jwtUtil.extractAllClaims(token);
        assertEquals(username, claims.getSubject());
        assertEquals(roles, claims.get("roles"));
    }

    @Test
    void validateToken_WithExpiredToken_ReturnsFalse() throws InterruptedException {
        // Arrange: Short-lived token (1 ms)
        JwtUtil shortLivedJwtUtil = new JwtUtil(SECRET, 1);
        String token = shortLivedJwtUtil.generateToken("admin", List.of("ROLE_ADMIN"));

        Thread.sleep(10); // Wait for expiration

        // Act & Assert
        assertFalse(jwtUtil.validateToken(token));
    }

    @Test
    void validateToken_WithTamperedToken_ReturnsFalse() {
        // Arrange
        String token = jwtUtil.generateToken("admin", List.of("ROLE_ADMIN"));
        String tamperedToken = token + "corrupted";

        // Act & Assert
        assertFalse(jwtUtil.validateToken(tamperedToken));
    }
}