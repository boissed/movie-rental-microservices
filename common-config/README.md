# Common Config Library

Part of the **movie-rental-microservices** architecture.  
A shared, plug-and-play Java auto-configuration library providing standardized 1-based pagination resolvers, fail-fast boundary validation, customized OpenAPI / Swagger UI schemas, and optimized jOOQ settings across all backend microservices (`film-service`, `rental-service`, `customer-service`, and `notification-service`).

---

## ️ Tech Stack & Key Dependencies

* **Java 17** (Standard LTS)
* **Spring Boot 3.x** (`spring-boot-starter-web`)
* **Spring Data Commons** (`Pageable`, `PageRequest`, `Sort`)
* **jOOQ** (`spring-boot-starter-jooq`)
* **SpringDoc OpenAPI** (`springdoc-openapi-starter-webmvc-ui:2.7.0`)
* **Lombok**
* **JSpecify** (`org.jspecify:jspecify:1.0.0` - standard Java null-safety annotations like `@NonNull`)

---

##  Features & Architectural Capabilities

* **Plug-and-Play Auto-Configuration**: Services automatically load `JooqConfig`, `PageableConfiguration`, and `OpenApiConfiguration` without needing extra `@Import` or `@ComponentScan` annotations on their `@SpringBootApplication` class.
* **1-Based Pagination & Fail-Fast Validation**:
  * Enforces natural 1-indexed pagination (`?page=1` instead of `0`) across all paginated REST endpoints.
  * Validates boundary rules (`page >= 1`, `minPageSize <= size <= maxPageSize`, non-numeric handling) with informative `400 Bad Request` messages before controller execution.
  * Maps 1-based HTTP requests transparently to 0-based Spring Data `Pageable` instances for database (`LIMIT / OFFSET`) and in-memory pagination.
* **Startup Property Validation (`@PostConstruct`)**: Prevents runtime errors by performing fail-fast validation on pagination configuration bounds during Spring Boot application startup.
* **Standardized OpenAPI / Swagger UI Customizers**: Dynamically injects 1-based pagination parameter descriptions, boundary minimums/maximums, and service metadata into OpenAPI specifications.
* **Optimized jOOQ Configuration**: Preconfigures type-safe Java Record mapping, query logging, and schema-omitted SQL generation while conditionally backing off for non-relational services (`notification-service`).
* **Clean Architectural Separation**: Excluded from `api-gateway` to preserve strict separation between the reactive WebFlux gateway stack and downstream Spring MVC / Servlet services.

---

## ️ Architecture & Consuming Services Matrix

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

### 1. jOOQ Configuration (`JooqConfig`)
Centralizes standard jOOQ settings (`org.jooq.conf.Settings`) for relational database microservices (`film-service`, `rental-service`, `customer-service`). 

Inside `common-config`, `JooqConfig` uses Spring condition annotations:
* **`@ConditionalOnClass(Settings.class)`**: Automatically activates when `Settings.class` is on the classpath (i.e. when a microservice includes `spring-boot-starter-jooq` in its `pom.xml`), and safely skips activation for non-relational services (like `notification-service`).
* **`@ConditionalOnMissingBean`**: Provides the default bean while allowing any microservice to supply its own custom `Settings` bean if needed.

**Configured Settings:**
* **Record Mapping (`withMapRecordComponentParameterNames(true)`)**: 
  * Allows jOOQ to automatically map SQL query projections directly into Java 17 immutable `record` DTOs by matching column names to record constructor parameters without reflection boilerplate.
* **Schema Agnostic (`withRenderSchema(false)`)**: 
  * Instructs jOOQ to omit database schema names (e.g. `film_db.`, `rental_db.`) from generated SQL queries (rendering `SELECT * FROM film` instead of `SELECT * FROM film_db.film`).
  * **Why this matters**: Keeps SQL queries portable across local development schemas, isolated Docker test containers, CI/CD pipelines, and cloud database environments without hardcoding schema names in the code.
* **Optimistic Locking Disabled (`withExecuteWithOptimisticLocking(false)`)**:
  * Tells jOOQ not to expect or enforce automatic version-checking columns (e.g., `version` or `last_updated_at` timestamps) during record updates.
  * **Why this matters**: Our database tables use standard relational schema designs without dedicated concurrency version columns. Disabling this setting ensures jOOQ executes clean, direct SQL `UPDATE` statements without throwing missing-version exceptions. This is the intended setting for both development and production.
* **Execution Logging (`withExecuteLogging(true)`)**:
  * Enables jOOQ's query execution listener to forward executed SQL statements and bind variables to SLF4J/Logback.
  * In local development, developers can see full SQL queries by setting logging levels to `DEBUG`. In production, query verbosity is cleanly controlled via standard Spring Boot log level configuration (`logging.level.org.jooq=WARN`).

---

### 2. OpenAPI & Swagger UI Configuration (`OpenApiConfiguration`)
Standardizes interactive API documentation dynamically via SpringDoc OpenAPI:
* **Service Metadata (`customOpenAPI`)**: Automatically injects service title, version, and description configured in `app.openapi.*`.
* **1-Based Pagination Customizer (`customPageableOpenApiCustomizer`)**: Dynamically updates OpenAPI docs so that `page`, `size`, and `sort` query parameters display 1-based indexing (`minimum: 1`), configured min/max page limits, and sort syntax guidelines.

---

### 3. Pagination Configuration
Registers `ValidatingPageableResolver` as the primary Spring MVC argument resolver via `PageableConfiguration`:
* **`setOneIndexedParameters(true)`**: Informs Spring Data that HTTP query parameters are 1-based (`?page=1` maps to internal 0-based page index `0`).
* **Dynamic Parameter Lookup**: Uses `getPageParameterName()` (`"page"`) and `getSizeParameterName()` (`"size"`) to extract query parameters dynamically according to Spring Data conventions.
* **`MethodParameter`**: An object containing runtime metadata about a controller method argument (its type, name, annotations, and position).

#### How Spring Uses `MethodParameter`
```
Controller Endpoint:
@GetMapping("/api/films")
public ResponseEntity<PagedResponse<FilmDto>> getFilms(Pageable pageable)
                                                           │
                                                           ▼
                                [ Java Reflection Inspection ]
                     Spring inspects the method signature at runtime:
                     - Parameter Name: "pageable"
                     - Parameter Type: org.springframework.data.domain.Pageable.class
                     - Parameter Position: Index 0
                                                           │
                                                           ▼
                               [ Wraps into MethodParameter ]
                     Spring packages this metadata into a MethodParameter object
                                                           │
                                                           ▼
                            [ Passed to ValidatingPageableResolver ]
  1. supportsParameter(methodParameter):
     Checks: Is parameter type == Pageable.class? (YES ➔ handle this parameter)
  2. resolveArgument(methodParameter, ...):
     Reads HTTP query (?page=1&size=20), validates boundaries, builds PageRequest,
     and passes the final Pageable object into getFilms(pageable)!
```

---

##  Deep Dive: 1-Indexed Pagination & Argument Resolution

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

## ⚙️ Configuration Properties & Startup Lifecycle

Pagination and OpenAPI properties are loaded and validated when the Spring Boot application boots:

```
[ application.properties ] ➔ Binds to PaginationProperties (@ConfigurationProperties)
                                      │
                                      ▼
                        [ @PostConstruct validate() ]
      - Ensures minPageSize >= 1
      - Ensures maxPageSize >= minPageSize
      - Ensures defaultPageSize is within [minPageSize, maxPageSize]
      (If invalid: throws IllegalArgumentException & halts startup immediately)
                                      │
                                      ▼
                      [ Injected into PageableConfiguration ]
      Configures fallback defaults and limits for ValidatingPageableResolver
```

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

##  Consuming Microservices Setup & Examples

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

##  Test Suite & Verification

The unit test suite validates argument resolution and boot-time configuration integrity:

* **`ValidatingPageableResolverTest`**: Tests 1-based to 0-based page index translation, valid fallback handling, and rejection of invalid inputs (`page < 1`, sizes outside `[min, max]`, and non-numeric query values).
* **`PaginationPropertiesTest`**: Tests fail-fast startup validation (`@PostConstruct`), verifying that invalid property bounds (`min < 1`, `max < min`, or default size out of bounds) immediately throw an `IllegalArgumentException` and halt boot.

---

##  Building and Running Tests

To compile the library, execute all unit tests, and install the artifact into your local Maven cache (`~/.m2/repository`):

```bash
# Run unit tests
mvn test

# Build and install to local Maven repository
mvn clean install
```