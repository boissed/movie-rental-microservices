# Common Config Library

Part of the **movie-rental-microservices** architecture.  
A shared Java library that provides centralized auto-configuration, standard pagination resolvers, OpenAPI customizers, and jOOQ settings across all microservices (`film-service`, `rental-service`, etc.).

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

2. **1-Based Pagination & Size Validation:**
    - Enforces 1-indexed pagination (`page=1` instead of `0`).
    - Validates `minPageSize` and `maxPageSize` limits before delegating to Spring's resolution.
    - Configurable fallback sorting and page size per microservice.

3. **Standardized OpenAPI / Swagger UI Setup:**
    - Customizes OpenAPI schema definitions dynamically for paginated endpoints.
    - Configurable service metadata (title, version, description) via `application.properties`.

4. **Optimized jOOQ Configuration:**
    - Preconfigures type-safe Java Record mapping, query logging, and schema rendering behavior.

---

## Installation & Usage

### 1. Add Dependency to Microservice POM

Add `common-config` to the `pom.xml` of your microservice (e.g., `film-service`, `rental-service`):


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

### In `film-service/src/main/resources/application.properties`

# Pagination
```markdown
app.pagination.min-page-size=1
app.pagination.max-page-size=100
app.pagination.default-page-size=20
app.pagination.default-sort-property=filmId
app.pagination.default-sort-direction=ASC
```

# OpenAPI Metadata
```markdown
app.openapi.title=Film Service API
app.openapi.version=1.0
app.openapi.description=RESTful API for managing films and actors
```

### In `rental-service/src/main/resources/application.properties`

# Pagination
```markdown
app.pagination.min-page-size=1
app.pagination.max-page-size=100
app.pagination.default-page-size=20
app.pagination.default-sort-property=rentalId
app.pagination.default-sort-direction=ASC
```

# OpenAPI Metadata
```markdown
app.openapi.title=Rental Service API
app.openapi.version=1.0
app.openapi.description=RESTful API for managing rentals and customer transactions
```
---

## Module Structure

| Package / Directory | File | Purpose |
|---------------------|---|---|
| `config.jooq`       | `JooqConfig.java` | Standard jOOQ `Settings` (Java Record mapping, query logging) |
| `config.pagination` | `PageableConfiguration.java` | Registers custom `ValidatingPageableResolver` into Spring MVC |
| `config.pagination` | `ValidatingPageableResolver.java` | 1-based page index validation & boundary checks |
| `config.openapi`    | `OpenApiConfiguration.java` | Dynamic OpenAPI metadata & pagination schema customizers |
| `config.properties` | `PaginationProperties.java` | Configuration properties for `app.pagination.*` |
| `config.properties` | `OpenApiProperties.java` | Configuration properties for `app.openapi.*` |
| `META-INF/spring`   | `AutoConfiguration.imports` | Spring Boot 3 auto-configuration registry |

---

## Building the Module

To compile and install `common-config` into your local Maven repository:

`mvn clean install`