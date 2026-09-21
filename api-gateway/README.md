# API Gateway Service

Part of the **movie-rental-microservices** architecture.  
Acts as the single entry point (Reverse Proxy & Edge Server) for all external client traffic. Responsible for dynamic request routing, non-blocking asynchronous request handling, stateless JWT authentication, and propagating identity headers downstream.

---

## Tech Stack
- **Java 17**
- **Spring Boot 3.5.x**
- **Spring Cloud Gateway (Server WebFlux / Netty reactive stack)**
- **JJWT (Java JWT 0.12.x)**
- **Spring Boot Actuator** (Health checks and gateway route inspection)
- **Lombok**
- **JUnit 5 & Mockito (WebTestClient)**

---

## Architecture Overview

                     +----------------------------+
                     |  Client (Browser / Postman) |
                     +--------------+-------------+
                                    |
                                    | :8080 (Single Entry Point)
                                    v
                     +----------------------------+
                     |        API GATEWAY         |
                     |  • Dynamic Routing Proxy   |
                     |  • JwtAuthenticationFilter |
                     |  • Local AuthController    |
                     +--------------+-------------+
                                    |
            +-----------------------+-----------------------+
            | (Forwards request with X-User-* identity headers)
            |
            +--> Film Service          (:8081)  --> /api/films/**, /api/actors/**
            +--> Rental Service        (:8082)  --> /api/rentals/**
            +--> Customer Service      (:8083)  --> /api/customers/**
            +--> Notification Service  (:8084)  --> /api/notifications/**

---

## Service Configuration

The gateway runs on port `8080`.

Key properties in `application.properties`:

```properties
# ===================================================================
# Server & Application Configuration
# ===================================================================
server.port=8080
spring.application.name=api-gateway

# ===================================================================
# Spring Cloud Gateway WebFlux Routes
# ===================================================================

# 1. Film Service (Port: 8081)
spring.cloud.gateway.server.webflux.routes[0].id=film-service
spring.cloud.gateway.server.webflux.routes[0].uri=http://localhost:8081
spring.cloud.gateway.server.webflux.routes[0].predicates[0]=Path=/api/films/**, /api/actors/**

# 2. Rental Service (Port: 8082)
spring.cloud.gateway.server.webflux.routes[1].id=rental-service
spring.cloud.gateway.server.webflux.routes[1].uri=http://localhost:8082
spring.cloud.gateway.server.webflux.routes[1].predicates[0]=Path=/api/rentals/**

# 3. Customer Service (Port: 8083)
spring.cloud.gateway.server.webflux.routes[2].id=customer-service
spring.cloud.gateway.server.webflux.routes[2].uri=http://localhost:8083
spring.cloud.gateway.server.webflux.routes[2].predicates[0]=Path=/api/customers/**

# 4. Notification Service (Port: 8084)
spring.cloud.gateway.server.webflux.routes[3].id=notification-service
spring.cloud.gateway.server.webflux.routes[3].uri=http://localhost:8084
spring.cloud.gateway.server.webflux.routes[3].predicates[0]=Path=/api/notifications/**

# ===================================================================
# Actuator Management Endpoints
# ===================================================================
management.endpoints.web.exposure.include=health,info,gateway
management.endpoint.health.show-details=always
management.endpoint.gateway.access=unrestricted

# ===================================================================
# Security & JWT Configuration (Bootstrap Admin)
# ===================================================================
jwt.secret=404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970
jwt.expiration-ms=86400000

auth.admin.username=admin
auth.admin.password=adminpassword
```
---

## Route Mappings & Port Forwarding

| Service Name | Destination Port | Gateway Path Predicate            | Forwarded Headers |
|---|---|-----------------------------------|---|
| **Film Service** | `8081` | `/api/films/**`, `/api/actors/**` | `X-User-Subject`, `X-User-Roles` |
| **Rental Service** | `8082` | `/api/rentals/**`                 | `X-User-Subject`, `X-User-Roles` |
| **Customer Service** | `8083` | `/api/customers/**`               | `X-User-Subject`, `X-User-Roles` |
| **Notification Service** | `8084` | `/api/notifications/**`           | `X-User-Subject`, `X-User-Roles` |

---

## Authentication & Authorization Endpoints

### 1. Login (Public)
Authenticates the user and returns a signed HMAC-SHA256 JWT token.

- **Method:** `POST`
- **URL:** `/api/auth/login`
- **Request Body:**
  ```json
  {
    "username": "admin",
    "password": "adminpassword"
  }
  ```

- **Response Status:** `200 OK`
- **Response Body:**
  ```json
  {
    "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
    "tokenType": "Bearer",
    "username": "admin",
    "roles": [
      "ROLE_ADMIN"
    ]
  }
  ```

---

### 2. Logout (Protected)
Requires an active JWT token and instructs the client to discard its token.

- **Method:** `POST`
- **URL:** `/api/auth/logout`
- **Headers:** `Authorization: Bearer <token>`


- **Response Status:** `200 OK`
- **Response Body:**
  ```json
  {
    "message": "Logged out successfully"
  }
  ```

---

## Actuator & Monitoring Endpoints

- **Health Check (Public):** [http://localhost:8080/actuator/health](http://localhost:8080/actuator/health)
- **Info (Public):** [http://localhost:8080/actuator/info](http://localhost:8080/actuator/info)
- **Gateway Route Definitions:** [http://localhost:8080/actuator/gateway/routes](http://localhost:8080/actuator/gateway/routes)

---

## Error Handling

When authorization fails or tokens are missing/expired, the Gateway returns a standardized JSON response:

### Error Response Schema

```json 
{
  "error": "Missing or invalid Authorization header", 
  "status": 401 }
```

### Handled Status Codes
| HTTP Status | Error Type | Scenario / Cause |
|---|---|---|
| `401 UNAUTHORIZED` | `Authentication Error` | Missing `Authorization` header, invalid signature, expired token, or invalid credentials |
| `404 NOT FOUND` | `Route Not Found` | Requested route is not configured in the gateway |
| `500 INTERNAL SERVER ERROR` | `Gateway Error` | Downstream connection failure or reactive filter exception |

---

## Postman Automation Setup

To test endpoints smoothly without manually copying and pasting tokens:

1. **In `POST /api/auth/login`**:
   Go to the **Scripts &rarr; Post-response (Tests)** tab and paste:
   ```javascript
   if (pm.response.code === 200) {
       pm.environment.set("jwt_token", pm.response.json().token);
       console.log("JWT token saved to environment!");
   }
   ```
2. **In `POST /api/auth/logout`**:
   Go to the **Scripts &rarr; Post-response (Tests)** tab and paste:
   ```javascript
   if (pm.response.code === 200) {
       pm.environment.unset("jwt_token");
       console.log("JWT token cleared from environment!");
   }
   ```
3. **In Collection Authorization Tab**:
    * Set **Type** to `Bearer Token`.
    * Set **Token** to `{{jwt_token}}`.
    * Ensure downstream requests have their Authorization set to `Inherit auth from parent`.

---

## Testing

The module includes reactive slice tests and unit tests using **JUnit 5**, **Mockito**, and **Spring WebTestClient**.

### Run Tests

```bash 
 mvn test
```

---

## 🔮 Future Enhancements & Roadmap (Option 2 Architecture)

* **Dedicated `auth-service` & Database Isolation:**  
  Extract authentication into an independent `auth-service` backed by a dedicated credentials database table (`users`, `roles`, `password_hash`).
* **Separation of Auth Identity vs Customer Domain:**  
  Decouple authentication credentials from customer business data:
    * `auth-service` manages `users` (`auth_user_id`, `email`, `password_hash`, `roles`, `is_active`).
    * `customer-service` manages `customers` (`customer_id`, `auth_user_id`, profile details, rental history).
* **Spring Security & OAuth2 Resource Server Integration:**  
  Migrate from custom `GlobalFilter` to **Reactive Spring Security** (`spring-boot-starter-oauth2-resource-server` + `spring-boot-starter-security`) with `SecurityWebFilterChain` for automated JWT validation and role-based access control (RBAC).
* **Token Invalidation via Redis Blocklist / Refresh Tokens:**  
  Implement a Redis-backed distributed token revocation blocklist to immediately invalidate tokens upon server-side logout before their natural expiration.
* **Rate Limiting & Circuit Breaking:**  
  Integrate `RequestRateLimiter` (backed by Redis) and Resilience4j Circuit Breakers to prevent cascading failures across downstream microservices.
* **Network Isolation (Docker / Kubernetes):**  
  Bind downstream service ports (`8081`–`8084`) to internal virtual networks so that direct external bypass of the API Gateway is strictly prevented.