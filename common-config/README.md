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
* **Standardized OpenAPI / Swagger UI Customizers**: Dynamically injects 1-based pagination parameter descriptions, boundary minimums/maximums, and service metadata into OpenAPI specifications.
* **Optimized jOOQ Configuration**: Preconfigures type-safe Java Record mapping, query logging, and schema-omitted SQL generation while conditionally backing off for non-relational services (`notification-service`).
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

## ⚙️ Core Configuration Modules

### 1. jOOQ Auto-Configuration (`JooqConfig`)
The `JooqConfig` class provides a centralized, pre-tuned jOOQ `org.jooq.conf.Settings` bean for relational database microservices. It is protected by `@ConditionalOnClass(Settings.class)` and `@ConditionalOnMissingBean`, ensuring it activates only in services with jOOQ dependencies and permits individual microservice overrides.

* **Record Component Mapping (`withMapRecordComponentParameterNames(true)`)**: Enables automatic, reflection-free mapping of jOOQ query results directly into immutable Java 17 `record` DTO constructors by matching record component parameter names to SQL projection columns.
* **Schema Rendering Disabling (`withRenderSchema(false)`)**: Strips explicit database schema prefixes (e.g. `film_db.`, `rental_db.`) from generated SQL queries. This allows microservices to run seamlessly against isolated per-service schemas, dockerized containers, or test databases regardless of schema name.
* **Optimistic Locking Disabled (`withExecuteWithOptimisticLocking(false)`)**: Disables implicit jOOQ version/timestamp locking checks where explicit domain-driven logic is used.
* **SQL Query Logging (`withExecuteLogging(true)`)**: Enables structured DEBUG/TRACE query logging in development environments to inspect executed SQL and bind values.

---

### 2. OpenAPI & Swagger UI Auto-Configuration (`OpenApiConfiguration`)
The `OpenApiConfiguration` class configures SpringDoc OpenAPI documentation across all microservices using `@ConditionalOnClass(OpenAPI.class)`.

* **Custom Metadata (`customOpenAPI` bean)**: Builds the root `OpenAPI` specification using properties bound from `app.openapi.*` (`title`, `version`, `description`), allowing each microservice to advertise its own custom API metadata without defining boilerplate beans.
* **Dynamic Pageable Customizer (`customPageableOpenApiCustomizer` bean)**: Intercepts all REST operation endpoints in the generated OpenAPI contract that accept a Spring Data `Pageable` parameter and transforms their schema definitions:
  * **`page` parameter**: Sets parameter type to integer, sets minimum to `1`, documents 1-based indexing (`Page number (1-based, minimum: 1)`), and provides `example: 1`.
  * **`size` parameter**: Dynamically sets minimum and maximum boundaries based on `app.pagination.min-page-size` and `app.pagination.max-page-size`, sets the default value to `app.pagination.default-page-size`, and generates descriptive text (`Number of items per page (min: X, max: Y)`).
  * **`sort` parameter**: Adds format guidance: `Sorting criteria in the format: property(,asc|desc). Example: title,asc`.

---

### 3. Pagination Configuration (`PageableConfiguration` & `ValidatingPageableResolver`)
`PageableConfiguration` implements `WebMvcConfigurer` to register `ValidatingPageableResolver` at the front of Spring MVC's argument resolver chain (`resolvers.add(0, resolver)`).

* **`setOneIndexedParameters(true)`**: Informs Spring Data that HTTP query parameters are 1-based (`?page=1` maps to internal 0-based page index `0`).
* **`MethodParameter`**: Spring MVC metadata object representing the controller endpoint argument. Used by `supportsParameter(MethodParameter)` to identify `Pageable` parameters and by `resolveArgument(MethodParameter, ...)` to perform reflection-based argument binding.
* **Dynamic Parameter Lookup**: Uses `getPageParameterName()` (`"page"`) and `getSizeParameterName()` (`"size"`) to extract query parameters dynamically according to Spring Data conventions.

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

## 🧪 Test Suite & Verification

The test suite covers argument resolution, boundary validation, and fail-fast startup checks:

### 1. `ValidatingPageableResolverTest`
Unit tests for `ValidatingPageableResolver` using Mockito and Spring's `MockHttpServletRequest`:
* **`resolveArgument_WithValidParameters_ReturnsPageable`**: Verifies that 1-based `page=1` correctly resolves to an internal 0-based `Pageable` with `pageNumber = 0` and `size = 20`.
* **`resolveArgument_WithPageBelowOne_ThrowsIllegalArgumentException`**: Verifies that `page=0` throws an `IllegalArgumentException("Page must be at least 1")`.
* **`resolveArgument_WithSizeBelowMin_ThrowsIllegalArgumentException`**: Verifies that requesting a size less than `minPageSize` (e.g., `size=0`) throws a descriptive validation exception.
* **`resolveArgument_WithSizeAboveMax_ThrowsIllegalArgumentException`**: Verifies that requesting a size exceeding `maxPageSize` (e.g., `size=101`) throws an exception.
* **`resolveArgument_WithNonNumericPage_ThrowsIllegalArgumentException`**: Verifies that alphanumeric input (e.g., `page=abc`) is caught and reported as `"Page must be a valid number"`.
* **`resolveArgument_WithNonNumericSize_ThrowsIllegalArgumentException`**: Verifies that alphanumeric size input (e.g., `size=xyz`) throws `"Size must be a valid number"`.

### 2. `PaginationPropertiesTest`
Unit tests for fail-fast startup validation in `PaginationProperties`:
* **`validate_WithDefaultValues_DoesNotThrow`**: Ensures default properties instantiate and validate cleanly.
* **`validate_WithMinPageSizeLessThanOne_ThrowsIllegalArgumentException`**: Ensures setting `minPageSize = 0` fails startup with an explicit message.
* **`validate_WithMaxPageSizeLessThanMinPageSize_ThrowsIllegalArgumentException`**: Ensures inverted bounds (`minPageSize > maxPageSize`) abort startup.
* **`validate_WithDefaultPageSizeOutOfRange_ThrowsIllegalArgumentException`**: Ensures `defaultPageSize` values below `minPageSize` or above `maxPageSize` trigger startup validation failures.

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