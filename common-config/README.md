# Common Config Library

Part of the **movie-rental-microservices** architecture.  
A shared Java library that provides centralized auto-configuration, standard pagination resolvers, OpenAPI customizers, and jOOQ settings across all microservices (`film-service`, `customer-service`, `rental-service`, etc.).

---

## Tech Stack
- **Java 17**
- **Spring Boot 3.x (Spring MVC)**
- **Spring Data Commons**
- **jOOQ**
- **SpringDoc OpenAPI**
- **Lombok**
- **JSpecify**

---

## Features & Capabilities

1. **Spring Boot Auto-Configuration:**
   - Plug-and-play integration using Spring Boot 3's `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`.
   - Automatically registers shared beans without needing manual `@ComponentScan` or `@Import` in consuming services.

2. **1-Based Pagination & Boundary Validation:**
   - Enforces 1-indexed pagination (`page=1` instead of `0`) across all paginated endpoints.
   - Validates `page >= 1` and bounds `size` between `minPageSize` and `maxPageSize`.
   - Rejects invalid formats or negative numbers with descriptive HTTP `400 Bad Request` messages.

3. **Standardized OpenAPI / Swagger UI Setup:**
   - Customizes OpenAPI schema definitions dynamically for paginated endpoints to reflect 1-indexed parameters.
   - Configurable service metadata (title, version, description) via `application.properties`.

4. **Optimized jOOQ Configuration:**
   - Preconfigures type-safe Java Record mapping, query logging, and schema rendering behavior.

---

## Deep Dive: How 1-Indexed Pagination Works

All microservices in this project use 1-indexed pagination (where page `1` represents the first page) while relational databases (MariaDB) require 0-based `OFFSET` calculations. 

`common-config` handles this translation and validation transparently through **`ValidatingPageableResolver`** and **`PageableConfiguration`**.

### 1. End-to-End Request Lifecycle
*Example illustrated with `rental-service` on `GET /api/rentals/customer/{customerId}`:*

#### A. Success Flow (Happy Path)

```
HTTP Request: GET /api/rentals/customer/1?page=1&size=20
                            │
                            ▼
              [ Spring MVC DispatcherServlet ]
                            │
                            ▼
           [ ValidatingPageableResolver.java ]
  1. Validates that 'page' is an integer and >= 1 (page=1 valid)
  2. Validates that 'size' is between minPageSize (1) and maxPageSize (100) (size=20 valid)
  3. Translates 1-based page parameter to 0-based Pageable (page 1 -> pageNumber 0)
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

When an invalid pagination parameter is passed (e.g., `?page=0` or `?size=500`), `ValidatingPageableResolver` throws an `IllegalArgumentException` during argument resolution **before** the controller or service layer is ever reached:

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
                            ▼ (Exception bubbles up to ControllerAdvice)
             [ GlobalExceptionHandler.java ]
  @ExceptionHandler(IllegalArgumentException.class)
  ➔ Catches exception and formats standard Error Response
                            │
                            ▼
              [ HTTP 400 BAD REQUEST JSON ]
  {
    "timestamp": "2026-12-18T10:15:30.123",
    "status": 400,
    "error": "Bad Request",
    "message": "Page must be at least 1"
  }
```

---

### 2. Validation & Boundary Enforcement Rules

| Scenario | Input | `ValidatingPageableResolver` Behavior | HTTP Status / Message |
|---|---|---|---|
| **Valid first page** | `?page=1&size=20` | Resolves to internal `pageNumber = 0`, `size = 20` | `200 OK` |
| **Valid second page** | `?page=2&size=20` | Resolves to internal `pageNumber = 1`, `size = 20` | `200 OK` |
| **Invalid page zero** | `?page=0` | Throws `IllegalArgumentException("Page must be at least 1")` | `400 BAD REQUEST` |
| **Negative page** | `?page=-1` | Throws `IllegalArgumentException("Page must be at least 1")` | `400 BAD REQUEST` |
| **Non-numeric page** | `?page=abc` | Throws `IllegalArgumentException("Page must be a valid number")` | `400 BAD REQUEST` |
| **Page size too small** | `?size=0` | Throws `IllegalArgumentException("Size must be at least 1")` | `400 BAD REQUEST` |
| **Page size too large** | `?size=500` | Throws `IllegalArgumentException("Size must not exceed 100")` | `400 BAD REQUEST` |
| **Omitted parameters** | *(no params)* | Applies fallback defaults: page 1, default size (20), default sort | `200 OK` |

---

### 3. Frontend / API Consumer Best Practices
* **No Client-Side Math**: Web frontends (e.g., React, Vue, Angular), mobile apps, or API consumers (Postman, cURL) simply send natural page numbers: `page=1`, `page=2`, etc.
* **Response Reflection**: The response metadata's `pagination.page` always reflects the 1-based index matching user expectations.

---

## Configuration Properties, Defaults & Startup Validation

The `PaginationProperties` class (`@ConfigurationProperties(prefix = "app.pagination")`) binds and validates settings at boot time:

### 1. Default Fallback Values
If any property is omitted in a microservice's `application.properties`, Spring Boot falls back to the defaults defined in `PaginationProperties`:
* `app.pagination.min-page-size`: `1`
* `app.pagination.max-page-size`: `100`
* `app.pagination.default-page-size`: `20`
* `app.pagination.default-sort-property`: `id`
* `app.pagination.default-sort-direction`: `ASC`

### 2. Microservice Property Override
When a consuming service (e.g., `rental-service`) specifies properties in its own `application.properties`:
```properties
app.pagination.default-sort-property=rentalId
app.pagination.default-page-size=20
```
Spring Boot overrides the defaults with the service-specific values and supplies them directly to `ValidatingPageableResolver`.

### 3. Fail-Fast Startup Validation (`@PostConstruct`)
Immediately after Spring binds properties into `PaginationProperties`, its `@PostConstruct public void validate()` method executes:
* Checks that `minPageSize >= 1`.
* Checks that `maxPageSize >= minPageSize`.
* Checks that `defaultPageSize` is strictly within `[minPageSize, maxPageSize]`.

**If any configuration is invalid** (e.g., `default-page-size=200` while `max-page-size=100`), an `IllegalArgumentException` is thrown and **Spring Boot startup aborts immediately**. This ensures misconfigurations are caught at boot time rather than causing runtime errors.

---

## Installation & Usage

### 1. Add Dependency to Microservice POM

Add `common-config` to the `pom.xml` of your microservice (e.g., `film-service`, `customer-service`, `rental-service`):

```xml
<dependency>
    <groupId>com.example</groupId>
    <artifactId>common-config</artifactId>
    <version>0.0.1-SNAPSHOT</version>
</dependency>
```

---

## Configuration Properties Reference

Consuming microservices can customize their pagination constraints, default sort parameters, and OpenAPI metadata directly in `application.properties`.

### Complete Property Reference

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

---

## Example Service Configurations

### In `rental-service/src/main/resources/application.properties`
```properties
# Pagination
app.pagination.min-page-size=1
app.pagination.max-page-size=100
app.pagination.default-page-size=20
app.pagination.default-sort-property=rentalId
app.pagination.default-sort-direction=ASC

# OpenAPI Metadata
app.openapi.title=Rental Service API
app.openapi.version=1.0
app.openapi.description=RESTful API for managing rentals and customer transactions
```

### In `customer-service/src/main/resources/application.properties`
```properties
# Pagination
app.pagination.min-page-size=1
app.pagination.max-page-size=100
app.pagination.default-page-size=20
app.pagination.default-sort-property=customerId
app.pagination.default-sort-direction=ASC

# OpenAPI Metadata
app.openapi.title=Customer Service API
app.openapi.version=1.0
app.openapi.description=RESTful API for managing customers and addresses
```

---

## Module Structure

| Package / Directory | File | Purpose |
|---------------------|---|---|
| `config.jooq`       | `JooqConfig.java` | Standard jOOQ `Settings` (Java Record mapping, query logging) |
| `config.pagination` | `PageableConfiguration.java` | Registers custom `ValidatingPageableResolver` into Spring MVC |
| `config.pagination` | `ValidatingPageableResolver.java` | 1-based page index validation & boundary checks |
| `config.openapi`    | `OpenApiConfiguration.java` | Dynamic OpenAPI metadata & pagination schema customizers |
| `config.properties` | `PaginationProperties.java` | Configuration properties for `app.pagination.*` with fail-fast `@PostConstruct` validation |
| `config.properties` | `OpenApiProperties.java` | Configuration properties for `app.openapi.*` |
| `META-INF/spring`   | `AutoConfiguration.imports` | Spring Boot 3 auto-configuration registry |

---

## Building the Module

To compile and install `common-config` into your local Maven repository:

```bash
mvn clean install
```