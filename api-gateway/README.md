
# API Gateway Service

Part of the **movie-rental-microservices** architecture.  
Acts as the single entry point (Reverse Proxy & Edge Server) for all external client traffic. Responsible for non-blocking asynchronous request handling, dynamic request routing to downstream services (`film-service`, `rental-service`, `customer-service`, `notification-service`), stateless JWT validation (`JwtAuthenticationFilter`), and identity header propagation (`X-User-Subject`, `X-User-Roles`).

---

## 🚀 Features

* **Single Entry Point (Port 8080)**: Reverse proxy routing all client traffic to downstream microservices on internal ports (`8081`–`8084`).
* **Non-Blocking Reactive Stack**: Built on Spring Cloud Gateway with Spring WebFlux and Project Reactor (Netty engine).
* **Stateless JWT Authentication**: Validates HMAC-SHA256 Bearer tokens on protected routes using JJWT 0.12.x.
* **Identity & Role Propagation**: Decodes JWT claims and propagates `X-User-Subject` and `X-User-Roles` (e.g., `ROLE_ADMIN`) headers downstream.
* **Fail-Fast Early Filter Chain**: Executes `JwtAuthenticationFilter` with high precedence (`order = -100`) to reject unauthorized requests before routing.
* **Local Auth Bootstrap**: Provides built-in `/api/auth/login` and `/api/auth/logout` endpoints with in-memory admin credentials.
* **Actuator Route Inspection**: Exposes `/actuator/gateway/routes` and `/actuator/gateway/refresh` with unrestricted runtime access.

---

## ⚙️ Configuration & Ports

* **Gateway Port**: `8080`
* **Downstream Ports**:
  * `film-service`: `8081`
  * `rental-service`: `8082`
  * `customer-service`: `8083`
  * `notification-service`: `8084`

### Key Properties (`application.properties`)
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
# Security & JWT Configuration (Option 1 Bootstrap)
# ===================================================================
jwt.secret=404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970
jwt.expiration-ms=86400000

auth.admin.username=admin
auth.admin.password=adminpassword
```

---

## 🏛️ Architecture & Request Flow

```
                      +-----------------------------+
                      |  Client (Browser / Postman) |
                      +--------------+--------------+
                                     |
                                     | HTTP :8080 (Single Entry Point)
                                     v
                      +-----------------------------+
                      |         API GATEWAY         |
                      |  • JwtAuthenticationFilter  |
                      |    (Order: -100)            |
                      |  • Local AuthController     |
                      |  • Dynamic Routing Proxy    |
                      +--------------+--------------+
                                     |
             +-----------------------+-----------------------+
             | Mutates request with headers:                 |
             |   X-User-Subject: <username>                  |
             |   X-User-Roles: ROLE_ADMIN                    |
             |                                               |
             +--> Film Service          (:8081)  --> /api/films/**, /api/actors/**
             +--> Rental Service        (:8082)  --> /api/rentals/**
             +--> Customer Service      (:8083)  --> /api/customers/**
             +--> Notification Service  (:8084)  --> /api/notifications/**
```

---

## 🔀 Route Mappings & Header Forwarding

| Service Name | Destination URI | Gateway Path Predicates | Downstream Forwarded Headers |
|---|---|---|---|
| **Film Service** | `http://localhost:8081` | `/api/films/**`, `/api/actors/**` | `X-User-Subject`, `X-User-Roles` |
| **Rental Service** | `http://localhost:8082` | `/api/rentals/**` | `X-User-Subject`, `X-User-Roles` |
| **Customer Service** | `http://localhost:8083` | `/api/customers/**` | `X-User-Subject`, `X-User-Roles` |
| **Notification Service** | `http://localhost:8084` | `/api/notifications/**` | `X-User-Subject`, `X-User-Roles` |

---

## 🔐 Authentication & Authorization Endpoints

### 1. User Login (Public)
Authenticates credentials and returns a signed HMAC-SHA256 JWT Bearer token.

* **Method**: `POST`
* **URL**: `/api/auth/login`
* **Request Body**:
  ```json
  {
    "username": "admin",
    "password": "adminpassword"
  }
  ```
* **Response Status**: `200 OK`
* **Sample Response**:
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

### 2. User Logout (Protected)
Instructs the client to discard the session token.

* **Method**: `POST`
* **URL**: `/api/auth/logout`
* **Headers**: `Authorization: Bearer <token>`
* **Response Status**: `200 OK`
* **Sample Response**:
  ```json
  {
    "message": "Logged out successfully"
  }
  ```

---

## 🛡️ Security Filter Behavior & Whitelisting

### Lightweight GlobalFilter vs Spring SecurityContext
* This service uses a lightweight **`GlobalFilter` (`JwtAuthenticationFilter`)** with JJWT rather than `spring-boot-starter-security`.
* No in-memory `SecurityContext` or `UsernamePasswordAuthenticationToken` is created on the Gateway.
* Every request is verified statelessly at the edge; valid claims are immediately serialized and forwarded downstream via `X-User-Subject` and `X-User-Roles` headers.

### Whitelisted (Public) Endpoints:
The following paths bypass JWT token inspection:
* `POST /api/auth/login`
* `GET /actuator/health`
* `GET /actuator/info`

### Protected Endpoints (Requires `Authorization: Bearer <token>`):
* All downstream microservice routes (`/api/films/**`, `/api/actors/**`, `/api/rentals/**`, `/api/customers/**`, `/api/notifications/**`)
* `POST /api/auth/logout`
* `/actuator/gateway/**` (e.g., `/actuator/gateway/routes`, `/actuator/gateway/refresh`)

---

## 📊 Actuator & Monitoring Endpoints

* **Health Check (Public)**: [http://localhost:8080/actuator/health](http://localhost:8080/actuator/health)
* **Application Info (Public)**: [http://localhost:8080/actuator/info](http://localhost:8080/actuator/info)
* **Active Routes (Protected - Bearer Token Required)**: [http://localhost:8080/actuator/gateway/routes](http://localhost:8080/actuator/gateway/routes)
* **Reload Routing Table (Protected - Bearer Token Required)**:
  ```bash
  curl -X POST http://localhost:8080/actuator/gateway/refresh \
       -H "Authorization: Bearer <JWT_TOKEN>"
  ```

---

## ⚠️ Standardized Error Handling

When authorization fails or tokens are missing/expired, the Gateway returns a standardized JSON error response:

```json
{
  "error": "Missing or invalid Authorization header",
  "status": 401
}
```

### Handled Status Codes
| HTTP Status | Error Type | Scenario / Cause |
|---|---|---|
| `401 UNAUTHORIZED` | `Authentication Error` | Missing `Authorization` header, invalid signature, expired token, or invalid credentials |
| `404 NOT FOUND` | `Route Not Found` | Requested route is not configured in the gateway routing table |
| `500 INTERNAL SERVER ERROR` | `Gateway Error` | Downstream connection failure or reactive filter processing error |

---

## 📮 Postman Automation Setup

To test protected endpoints seamlessly without manual token copying:

### 1. In `POST /api/auth/login`:
Go to the **Scripts &rarr; Post-response (Tests)** tab and paste:
```javascript
if (pm.response.code === 200) {
    pm.environment.set("jwt_token", pm.response.json().token);
    console.log("JWT token saved to environment!");
}
```

### 2. In `POST /api/auth/logout`:
Go to the **Scripts &rarr; Post-response (Tests)** tab and paste:
```javascript
if (pm.response.code === 200) {
    pm.environment.unset("jwt_token");
    console.log("JWT token cleared from environment!");
}
```

### 3. Collection & Request Authorization Configuration:
* **At the Postman Collection Level**:
  * Open the collection **Authorization** tab.
  * Set **Auth Type** dropdown to `Bearer Token`.
  * Set **Token** to `{{jwt_token}}`.
* **At the Request Level (e.g., `GET {{api-gateway-url}}/api/films`)**:
  * Open the request **Authorization** tab.
  * Select **Auth Type** dropdown: `Bearer Token` (or `Inherit auth from parent`).
  * In the right panel, Postman displays:
    * **Title**: `Bearer Token Inherited`
    * **Auth Type**: `Bearer Token`
    * **Token**: `{{jwt_token}}`

---

## 🛠️ How to Run & Build

```bash
# 1. Run unit and reactive slice tests
mvn test

# 2. Start the API Gateway locally
mvn spring-boot:run
```

---

## 🗺️ Future Enhancements & Roadmap (Option 2 Architecture)

* **Dedicated `auth-service` & Database Isolation**: Extract authentication into an independent service backed by a dedicated credentials schema (`users`, `roles`, `password_hash`).
* **Decouple Auth Identity vs Customer Domain**:
  * `auth-service` manages credentials (`auth_user_id`, `email`, `password_hash`, `roles`, `is_active`).
  * `customer-service` manages customer profiles (`customer_id`, `auth_user_id`, address, rental history).
* **Spring Security & OAuth2 Resource Server**: Migrate from custom `GlobalFilter` to **Reactive Spring Security** (`SecurityWebFilterChain`) for automated JWT validation and role-based access control (RBAC).
* **Distributed Token Revocation (Redis Blocklist)**: Implement a Redis-backed token revocation blocklist to invalidate tokens immediately upon logout before expiration.
* **Rate Limiting & Circuit Breaking**: Integrate `RequestRateLimiter` (Redis) and Resilience4j circuit breakers to prevent cascading downstream outages.
* **Network Isolation**: Restrict downstream ports (`8081`–`8084`) to internal container networks so all external traffic must pass through the Gateway.
```