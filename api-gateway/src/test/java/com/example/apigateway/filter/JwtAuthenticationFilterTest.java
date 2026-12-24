package com.example.apigateway.filter;

import com.example.apigateway.security.JwtUtil;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {

    @Mock
    private JwtUtil jwtUtil;

    @Mock
    private GatewayFilterChain filterChain;

    @Mock
    private Claims claims;

    private JwtAuthenticationFilter filter;

    @BeforeEach
    void setUp() {
        filter = new JwtAuthenticationFilter(jwtUtil);
    }

    @Test
    void filter_WhitelistedLoginEndpoint_PassesWithoutAuth() {
        // Arrange
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/auth/login").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        when(filterChain.filter(exchange)).thenReturn(Mono.empty());

        // Act & Assert
        StepVerifier.create(filter.filter(exchange, filterChain))
                .verifyComplete();

        verify(filterChain).filter(exchange);
        verifyNoInteractions(jwtUtil);
    }

    @Test
    void filter_WhitelistedHealthEndpoint_PassesWithoutAuth() {
        // Arrange
        MockServerHttpRequest request = MockServerHttpRequest.get("/actuator/health").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        when(filterChain.filter(exchange)).thenReturn(Mono.empty());

        // Act & Assert
        StepVerifier.create(filter.filter(exchange, filterChain))
                .verifyComplete();

        verify(filterChain).filter(exchange);
        verifyNoInteractions(jwtUtil);
    }

    @Test
    void filter_MissingAuthorizationHeader_Returns401Unauthorized() {
        // Arrange
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/films").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        // Act & Assert
        StepVerifier.create(filter.filter(exchange, filterChain))
                .verifyComplete();

        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
        verifyNoInteractions(filterChain);
        verifyNoInteractions(jwtUtil);
    }

    @Test
    void filter_InvalidAuthHeaderFormat_Returns401Unauthorized() {
        // Arrange: Header missing "Bearer " prefix
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/films")
                .header(HttpHeaders.AUTHORIZATION, "Basic token123")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        // Act & Assert
        StepVerifier.create(filter.filter(exchange, filterChain))
                .verifyComplete();

        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
        verifyNoInteractions(filterChain);
        verifyNoInteractions(jwtUtil);
    }

    @Test
    void filter_InvalidOrExpiredToken_Returns401Unauthorized() {
        // Arrange
        String token = "invalid.or.expired.jwt";
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/films")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        when(jwtUtil.validateToken(token)).thenReturn(false);

        // Act & Assert
        StepVerifier.create(filter.filter(exchange, filterChain))
                .verifyComplete();

        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
        verify(jwtUtil).validateToken(token);
        verifyNoInteractions(filterChain);
    }

    @Test
    void filter_ValidToken_EnrichesHeadersAndContinuesChain() {
        // 1. Arrange
        String token = "valid.jwt.token";
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/films")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        when(jwtUtil.validateToken(token)).thenReturn(true);
        when(jwtUtil.extractAllClaims(token)).thenReturn(claims);
        when(claims.getSubject()).thenReturn("admin");
        when(claims.get("roles")).thenReturn(List.of("ROLE_ADMIN"));
        when(filterChain.filter(any(ServerWebExchange.class))).thenReturn(Mono.empty());

        // 2. Act
        StepVerifier.create(filter.filter(exchange, filterChain))
                .verifyComplete();

        // 3. Assert (cleanly separated at the end)
        ArgumentCaptor<ServerWebExchange> captor = ArgumentCaptor.forClass(ServerWebExchange.class);
        verify(filterChain).filter(captor.capture());

        ServerWebExchange mutatedExchange = captor.getValue();
        assertEquals("admin", mutatedExchange.getRequest().getHeaders().getFirst("X-User-Subject"));
        assertEquals("ROLE_ADMIN", mutatedExchange.getRequest().getHeaders().getFirst("X-User-Roles"));
    }

    @Test
    void getOrder_ReturnsExpectedFilterOrder() {
        assertEquals(-100, filter.getOrder());
    }
}