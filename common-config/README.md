# Common Config Library

Part of the **movie-rental-microservices** architecture.  
A shared, plug-and-play Java auto-configuration library providing standardized 1-based pagination resolvers, fail-fast boundary validation, customized OpenAPI / Swagger UI schemas, and optimized jOOQ settings across all backend microservices (`film-service`, `rental-service`, `customer-service`, and `notification-service`).

---

## 🛠️ Tech Stack & Key Dependencies

* **Java 17** (Standard LTS)
* **Spring Boot 3.x** (`spring-boot-starter-web`)
* **Spring Data Commons** (`Pageable`, `PageRequest`, `Sort`)
* **jOOQ** (`spring-boot-starter-jooq`)
* **SpringDoc OpenAPI** (`springdoc-openapi-starter-webmvc-ui:2.7.0`)
* **Lombok**
* **JSpecify** (`org.jspecify:jspecify:1.0.0`)

---

## 🌟 Features & Architectural Capabilities

* **Spring Boot 3 Auto-Configuration (SPI)**: Automatically registers shared configuration beans via `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`. Eliminates boilerplate `@ComponentScan` and `@Import` across consuming services.
* **1-Based Pagination & Fail-Fast Validation**:
  * Enforces natural 1-indexed pagination (`?page=1` instead of `0`) across all paginated REST endpoints.
  * Validates boundary rules (`page >= 1`, `minPageSize <= size <= maxPageSize`, non-numeric handling) with informative `400 Bad Request` messages before controller execution.
  * Maps 1-based HTTP requests transparently to 0-based Spring Data `Pageable` instances for database (`LIMIT / OFFSET`) and in-memory pagination.
* **Startup Property Validation (`@PostConstruct`)**: Prevents runtime errors by performing fail-fast validation on pagination configuration bounds during Spring Boot application startup.
* **Standardized OpenAPI / Swagger UI Schemas**: Dynamically injects 1-based pagination parameter descriptions, boundary minimums/maximums, and service metadata into OpenAPI specs.
* **Conditional jOOQ Configuration**: Preconfigures type-safe Java Record mapping, query logging, and schema-omitted SQL generation while conditionally backing off for non-relational services (`notification-service`).
* **Clean Architectural Separation**: Excluded from `api-gateway` to preserve strict separation between the reactive WebFlux gateway stack and downstream Spring MVC / Servlet services.

---

## 🏗️ Architecture & Consuming Services Matrix

```
                      ┌────────────────────────────────────────────────────────┐
                      │              api-gateway (:8080)                       │
                      │       Spring Cloud Gateway / WebFlux (Reactive)        │
                      │         (Does NOT consume common-config)               │
                      └──────────────────────────┬─────────────────────────────┘
                                                 │ HTTP Reverse Proxy
                     ┌───────────────────────────┼────────────────────────────┐
                     ▼                           ▼                            ▼
       ┌───────────────────────────┐ ┌───────────────────────────┐ ┌───────────────────────────┐
       │    film-service (:8081)   │ │   rental-service (:8082)  │ │  customer-service (:8083) │
       │      Spring MVC / jOOQ    │ │     Spring MVC / jOOQ     │ │     Spring MVC / jOOQ     │
       │    consumes common-config │ │   consumes common-config  │ │   consumes common-config  │
       └─────────────┬─────────────┘ └─────────────┬─────────────┘ └─────────────┬─────────────┘
                     │                             │ (Publishes Events)          │
                     │                             ▼                             │
                     │                    [ RabbitMQ Broker ]                    │
                     │                             │                             │
                     │                             ▼ (Consumes Events)           │
                     │               ┌───────────────────────────┐               │
                     │               │ notification-service(:8084)│               │
                     │               │    Spring MVC / In-Memory │               │
                     │               │   consumes common-config  │               │
                     │               └─────────────┬─────────────┘               │
                     │                             │                             │
                     └─────────────────────────────┴─────────────────────────────┘
                                                   │
                                                   ▼
                                    ┌─────────────────────────────┐
                                    │    common-config Library    │
                                    │  - ValidatingPageableResolver
                                    │  - PageableConfiguration    │
                                    │  - OpenApiConfiguration     │
                                    │  - JooqConfig               │
                                    └─────────────────────────────┘
```

### Module Service Support

| Microservice | Port | Storage / Engine | Auto-Configured Features | Default Sort Property |
|---|---|---|---|---|
| **`film-service`** | `8081` | MariaDB (`film_db`) + jOOQ | Pagination, OpenAPI, jOOQ Settings | `filmId` (ASC) |
| **`rental-service`** | `8082` | MariaDB (`rental_db`) + jOOQ | Pagination, OpenAPI, jOOQ Settings | `rentalId` (ASC) |
| **`customer-service`** | `8083` | MariaDB (`customer_db`) + jOOQ | Pagination, OpenAPI, jOOQ Settings | `customerId` (ASC) |
| **`notification-service`**| `8084` | In-Memory Deque + RabbitMQ | Pagination, OpenAPI (jOOQ backed off) | `createdAt` (DESC) |
| **`api-gateway`** | `8080` | Reactive / Netty Proxy | *N/A (Excluded - WebFlux stack)* | *N/A* |

---

## 🔍 Deep Dive: 1-Indexed Pagination & Argument Resolution

All microservices in this architecture expose 1-indexed pagination (`page=1` is the first page) while underlying relational databases (MariaDB `OFFSET`) and list slices require 0-based offsets.

### 1. End-to-End Request Lifecycle
*Illustrated using `rental-service` on `GET /api/rentals/customer/{customerId}`:*

#### A. Success Flow (Happy Path)

```
HTTP Request: GET /api/rentals/customer/1?page=1&size=20
                            │
                            ▼
              [ Spring MVC DispatcherServlet ]
                            │
                            ▼
           [ ValidatingPageableResolver.java ]
  1. Inspects MethodParameter (verifies target type is Pageable.class)
  2. Extracts parameters via getPageParameterName() ("page") and getSizeParameterName() ("size")
  3. Validates page >= 1 and minPageSize <= size <= maxPageSize
  4. Translates 1-based page query into 0-based Pageable (page 1 -> pageNumber 0)
                            │
                            ▼ (Injects Spring Data Pageable)
      [ RentalController.getCustomerRentalHistory(customerId, pageable) ]
                            │
                            ▼
        [ RentalService.getCustomerRentalHistory(customerId, pageable) ]
  Calculates database offset: offset = pageable.getPageNumber() * pageSize
  (For page=1: offset = 0 * 20 = 0)
                            │
                            ▼
            [ RentalRepository.java -> MariaDB Query ]
  SELECT * FROM rental WHERE customer_id = 1 LIMIT 20 OFFSET 0
                            │
                            ▼
              [ PagedResponse<RentalDto> JSON Response ]
  {
    "data": [...],
    "pagination": { "page": 1, "size": 20, "total": 32, "totalPages": 2 }
  }
```

---

#### B. Exception & Validation Flow (Invalid Page / Size)

When an invalid pagination parameter is passed (e.g., `?page=0`, `?size=500`, or `?page=abc`), `ValidatingPageableResolver` throws an `IllegalArgumentException` during argument resolution **before** the controller or service layer executes:

```
HTTP Request: GET /api/rentals/customer/1?page=0
                            │
                            ▼
              [ Spring MVC DispatcherServlet ]
                            │
                            ▼
           [ ValidatingPageableResolver.java ]
  Checks page: requestedPage (0) < 1
  ➔ Throws new IllegalArgumentException("Page must be at least 1")
                            │
                            ▼ (Bubbles up to GlobalExceptionHandler)
             [ GlobalExceptionHandler.java ]
  @ExceptionHandler(IllegalArgumentException.class)
  ➔ Catches exception and formats standard Error Response
                            │
                            ▼
              [ HTTP 400 BAD REQUEST JSON ]
  {
    "timestamp": "2026-12-25T10:15:30.123",
    "status": 400,
    "error": "Bad Request",
    "message": "Page must be at least 1"
  }
```

---

### 2. Validation & Boundary Enforcement Rules

| Scenario | HTTP Input | `ValidatingPageableResolver` Action | Result / HTTP Status |
|---|---|---|---|
| **Valid first page** | `?page=1&size=20` | Resolves to internal `pageNumber = 0`, `size = 20` | `200 OK` |
| **Valid subsequent page** | `?page=3&size=20` | Resolves to internal `pageNumber = 2`, `size = 20` | `200 OK` |
| **Invalid page zero** | `?page=0` | Throws `IllegalArgumentException("Page must be at least 1")` | `400 BAD REQUEST` |
| **Negative page** | `?page=-1` | Throws `IllegalArgumentException("Page must be at least 1")` | `400 BAD REQUEST` |
| **Non-numeric page** | `?page=abc` | Throws `IllegalArgumentException("Page must be a valid number")` | `400 BAD REQUEST` |
| **Page size below minimum** | `?size=0` | Throws `IllegalArgumentException("Size must be at least 1")` | `400 BAD REQUEST` |
| **Page size above maximum** | `?size=500` | Throws `IllegalArgumentException("Size must not exceed 100")` | `400 BAD REQUEST` |
| **Non-numeric size** | `?size=xyz` | Throws `IllegalArgumentException("Size must be a valid number")` | `400 BAD REQUEST` |
| **Omitted parameters** | *(no params)* | Applies fallback defaults (`page=1`, `defaultPageSize`, default sort) | `200 OK` |

---

## 🧩 Core Classes & Architecture Reference

### 1. `setOneIndexedParameters(true)`
* **Definition**: A configuration switch on Spring Data's `PageableHandlerMethodArgumentResolver`.
* **What it does**: Tells Spring's parameter resolver that incoming HTTP page parameters are 1-based (where page `1` represents the first page) and should map to `pageNumber = 0` internally.
* **Where it is used**: Configured in `PageableConfiguration.java` when registering the custom resolver, and initialized in `ValidatingPageableResolverTest.java` during unit testing.

### 2. `MethodParameter`
* **Definition**: A Spring Framework utility class encapsulating compile-time and runtime **metadata** about a controller method argument (type, annotations, position, generic types).
* **What it does**: It allows `ValidatingPageableResolver` to inspect a controller method signature via reflection. It does not hold runtime values; it informs the resolver that the target parameter is `Pageable.class` so the resolver knows how to parse and bind the incoming HTTP request query parameters.
* **Where it is used**:
  * **Spring MVC**: Automatically generated for each controller endpoint argument.
  * **Argument Resolvers (`ValidatingPageableResolver`)**: Passed to `supportsParameter(MethodParameter)` and `resolveArgument(MethodParameter, ...)`.
  * **Unit Tests (`ValidatingPageableResolverTest`)**: Instantiated via reflection (`new MethodParameter(method, 0)`) to unit-test resolvers in isolation without a live web container.

### 3. Dynamic Parameter Resolution (`getPageParameterName()`, `getSizeParameterName()`)
* Inherited from Spring Data's base class to dynamically look up configured parameter names (`"page"` and `"size"`) rather than hardcoding string literals.

---

## ⚙️ Configuration Properties & Startup Validation

The `PaginationProperties` class (`@ConfigurationProperties(prefix = "app.pagination")`) binds and validates settings at application startup:

### 1. Default Configuration Properties

| Property | Type | Default Value | Description |
|---|---|---|---|
| `app.pagination.min-page-size` | `int` | `1` | Minimum allowed items per page |
| `app.pagination.max-page-size` | `int` | `100` | Maximum allowed items per page |
| `app.pagination.default-page-size` | `int` | `20` | Default page size when omitted in request |
| `app.pagination.default-sort-property` | `String` | `id` | Default entity field used for sorting |
| `app.pagination.default-sort-direction` | `String` | `ASC` | Default sort direction (`ASC` or `DESC`) |
| `app.openapi.title` | `String` | `API Documentation` | OpenAPI document title |
| `app.openapi.version` | `String` | `1.0` | OpenAPI API version |
| `app.openapi.description` | `String` | `RESTful API Documentation` | OpenAPI API description |

### 2. Startup Fail-Fast Validation (`@PostConstruct`)
Immediately after Spring Boot binds properties into `PaginationProperties`, its `@PostConstruct public void validate()` method executes:
* Validates `minPageSize >= 1`.
* Validates `maxPageSize >= minPageSize`.
* Validates that `defaultPageSize` is strictly within `[minPageSize, maxPageSize]`.

**If any configuration is invalid** (e.g., `default-page-size=200` while `max-page-size=100`), an `IllegalArgumentException` is thrown and **Spring Boot application startup aborts immediately**.

---

## 📦 Consuming Microservices Setup & Examples

### 1. Add Dependency to Microservice `pom.xml`

Add `common-config` to consuming microservices (`film-service`, `rental-service`, `customer-service`, `notification-service`):

```xml
<dependency>
    <groupId>com.example</groupId>
    <artifactId>common-config</artifactId>
    <version>0.0.1-SNAPSHOT</version>
</dependency>
```

---

### 2. Service-Specific `application.properties`

#### `film-service` (`application.properties`)
```properties
# Pagination Settings
app.pagination.min-page-size=1
app.pagination.max-page-size=100
app.pagination.default-page-size=20
app.pagination.default-sort-property=filmId
app.pagination.default-sort-direction=ASC

# OpenAPI Settings
app.openapi.title=Film Service API
app.openapi.version=1.0
app.openapi.description=RESTful API for managing films and actors

# Tell Spring Data Web that parameters are 1-indexed (SpringDoc reads this)
spring.data.web.pageable.one-indexed-parameters=true
```

#### `rental-service` (`application.properties`)
```properties
# Pagination Settings
app.pagination.min-page-size=1
app.pagination.max-page-size=100
app.pagination.default-page-size=20
app.pagination.default-sort-property=rentalId
app.pagination.default-sort-direction=ASC

# OpenAPI Metadata
app.openapi.title=Rental Service API
app.openapi.version=1.0
app.openapi.description=RESTful API for managing rentals and customer transactions

# Tell Spring Data Web that parameters are 1-indexed (SpringDoc reads this)
spring.data.web.pageable.one-indexed-parameters=true
```

#### `customer-service` (`application.properties`)
```properties
# Pagination Settings
app.pagination.min-page-size=1
app.pagination.max-page-size=100
app.pagination.default-page-size=20
app.pagination.default-sort-property=customerId
app.pagination.default-sort-direction=ASC

# OpenAPI Settings
app.openapi.title=Customer Service API
app.openapi.version=1.0
app.openapi.description=RESTful API for managing customers and their rentals

# Tell Spring Data Web that parameters are 1-indexed (SpringDoc reads this)
spring.data.web.pageable.one-indexed-parameters=true
```

#### `notification-service` (`application.properties`)
```properties
# Common-Config: OpenAPI Metadata
app.openapi.title=Notification Service API
app.openapi.version=1.0
app.openapi.description=RESTful API and RabbitMQ consumer for handling rental notifications

# Common-Config: Pagination Defaults
app.pagination.min-page-size=1
app.pagination.max-page-size=100
app.pagination.default-page-size=20
app.pagination.default-sort-property=createdAt
app.pagination.default-sort-direction=DESC
```

---

## 📁 Module Directory Structure

```
common-config/
├── pom.xml
├── README.md
└── src/
    ├── main/
    │   ├── java/com/example/common/config/
    │   │   ├── jooq/
    │   │   │   └── JooqConfig.java                 # Standard jOOQ Settings (Record mapping, SQL logging)
    │   │   ├── openapi/
    │   │   │   └── OpenApiConfiguration.java       # Dynamic OpenAPI metadata & pagination schema customizers
    │   │   ├── pagination/
    │   │   │   ├── PageableConfiguration.java      # Registers ValidatingPageableResolver into Spring MVC
    │   │   │   └── ValidatingPageableResolver.java # 1-based page index validation & boundary checks
    │   │   └── properties/
    │   │       ├── OpenApiProperties.java          # Configuration properties for app.openapi.*
    │   │       └── PaginationProperties.java       # Properties for app.pagination.* with @PostConstruct validation
    │   └── resources/
    │       └── META-INF/spring/
    │           └── org.springframework.boot.autoconfigure.AutoConfiguration.imports
    └── test/
        └── java/com/example/common/config/
            ├── pagination/
            │   └── ValidatingPageableResolverTest.java # Boundary & type conversion resolver tests
            └── properties/
                └── PaginationPropertiesTest.java       # @PostConstruct fail-fast validation tests
```

---

## 🔨 Building and Running Tests

To compile the library, execute all unit tests, and install the artifact into your local Maven cache (`~/.m2/repository`):

```bash
# Run unit tests
mvn test

# Build and install to local Maven repository
mvn clean install
```
```