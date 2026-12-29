# Movie Rental Microservices

[![Java](https://img.shields.io/badge/Java-17-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)](https://www.oracle.com/java/)
[![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.x-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![Spring Cloud Gateway](https://img.shields.io/badge/Spring_Cloud_Gateway-Reactive-6DB33F?style=for-the-badge&logo=spring&logoColor=white)](https://spring.io/projects/spring-cloud-gateway)
[![jOOQ](https://img.shields.io/badge/jOOQ-Type--Safe_SQL-40826D?style=for-the-badge&logo=databricks&logoColor=white)](https://www.jooq.org/)
[![MariaDB](https://img.shields.io/badge/MariaDB-10.x-003545?style=for-the-badge&logo=mariadb&logoColor=white)](https://mariadb.org/)
[![Liquibase](https://img.shields.io/badge/Liquibase-Schema_Migration-2F4F4F?style=for-the-badge&logo=liquibase&logoColor=white)](https://www.liquibase.com/)
[![RabbitMQ](https://img.shields.io/badge/RabbitMQ-AMQP_Broker-FF6600?style=for-the-badge&logo=rabbitmq&logoColor=white)](https://www.rabbitmq.com/)
[![Docker](https://img.shields.io/badge/Docker_Desktop-RabbitMQ_Container-2496ED?style=for-the-badge&logo=docker&logoColor=white)](https://www.docker.com/)
[![Maven](https://img.shields.io/badge/Apache_Maven-Multi--Module-C71A36?style=for-the-badge&logo=apachemaven&logoColor=white)](https://maven.apache.org/)

An enterprise-grade, distributed movie rental backend architected with **Spring Boot 3**, **Spring Cloud Gateway**, **jOOQ**, **MariaDB**, and **RabbitMQ**.

---

## 📌 Executive Architecture Overview

This project simulates a modern, cloud-ready movie rental platform partitioned into autonomous microservices according to domain boundaries. It demonstrates production-level distributed system design principles:

* **Database-per-Service Isolation**: Each domain microservice strictly owns its relational schema (`film_db`, `rental_db`, `customer_db`) on a local MariaDB instance with automated, version-controlled **Liquibase** migrations. Cross-domain table joins at the database level are eliminated.
* **Type-Safe SQL Querying with jOOQ**: Complex relational queries, joins, and pagination are executed through compile-time checked DSL query construction over generated Java metamodels, providing superior type safety and query predictability over ORMs.
* **Resilient Event-Driven Messaging ("Fat Events")**: Asynchronous domain events (`rental.created`, `rental.returned`) are published to **RabbitMQ** as self-contained, enriched payloads (containing `customerEmail`, `filmTitle`, identifiers). When `notification-service` consumes these events, it formats simulated customer emails with zero runtime HTTP calls back to other services.
* **Transactional Event Decoupling (`AFTER_COMMIT`)**: Database transactions are protected from message broker downtime using Spring's `@TransactionalEventListener(phase = AFTER_COMMIT)`. Messages are dispatched to RabbitMQ only after the MariaDB transaction commits successfully, preventing phantom notifications if database operations roll back.
* **Edge Security & Context Propagation**: A centralized **Spring Cloud Gateway** (`:8080`) built on Spring WebFlux handles reverse proxy routing, validates HMAC-SHA256 JWT Bearer tokens statelessly at the edge (`order = -100`), and forwards decoded identity headers (`X-User-Subject`, `X-User-Roles`) downstream.
  > 🔒 **Security Scope Note**: To focus on core microservices patterns and distributed data flows, the gateway provides built-in bootstrap authentication (`admin` with `ROLE_ADMIN`). All downstream microservice routes require a valid JWT token, while public access is strictly limited to `/api/auth/login`, `/actuator/health`, and `/actuator/info`.
* **Shared Auto-Configuration (`common-config`)**: Standardized 1-based indexed REST pagination, startup boundary validation (`@PostConstruct`), SpringDoc OpenAPI customization, and optimized jOOQ settings are encapsulated in a reusable, plug-and-play auto-configuration library.

---

## 🏛️ System Architecture & Inter-Service Flow

<pre>
                                  +------------------------------------+
                                  |     Client (Browser / Postman)     |
                                  +-----------------+------------------+
                                                    |
                                                    | 1. HTTP Request (Bearer JWT)
                                                    v
                                  +------------------------------------+
                                  |         API GATEWAY (:8080)        |
                                  |  • Reverse Proxy (Spring WebFlux)  |
                                  |  • JwtAuthenticationFilter (-100)  |
                                  |  • Local Auth: /api/auth/login     |
                                  +-----------------+------------------+
                                                    |
                     +------------------------------+------------------------------+
                     | Mutates request with forwarded identity headers:            |
                     |   X-User-Subject: &lt;username&gt;                                |
                     |   X-User-Roles: ROLE_ADMIN                                  |
                     |                                                             |
                     | 2. Routed HTTP Request (Forwarded Headers)                  |
                     v                                                             v
       +----------------------------+                                +----------------------------+
       |    film-service (:8081)    |&lt;--------------+                |  customer-service (:8083)  |
       |  • Catalog & Actor Search  |               |                |  • Profiles & Registration |
       |  • MariaDB: film_db        |               |                |  • MariaDB: customer_db    |
       +----------------------------+               |                +--------------+-------------+
                                                    |                               |
                                                    |                               | 2a. HTTP GET
                                                    | 2b. HTTP GET                  | /api/rentals/customer/{id}
                                                    | /api/films/{id}               | (RestClient)
                                                    | (RestClient)                  v
                                       +------------+---------------+  Active Rentals
                                       |   rental-service (:8082)   |&lt;--------------+
                                       |  • Rental Lifecycle        |
                                       |  • MariaDB: rental_db      |
                                       +--------------+-------------+
                                                      |
                                                      | 3. Transaction Commits in MariaDB
                                                      | 4. @TransactionalEventListener(AFTER_COMMIT)
                                                      |    Publishes Enriched "Fat Event"
                                                      v
                                       +----------------------------+
                                       |    RABBITMQ TOPIC BROKER   |
                                       |   Exchange: rental-events  |
                                       |   Keys: rental.created,    |
                                       |         rental.returned    |
                                       +--------------+-------------+
                                                      |
                                                      | 5. Asynchronous Consumption
                                                      |    (Zero runtime HTTP lookups)
                                                      v
                                       +----------------------------+
                                       | notification-service(:8084)|
                                       |  • Logs Simulated Emails   |
                                       |  • In-Memory Deque Store   |
                                       |  • GET /api/notifications  |
                                       +----------------------------+
</pre>

---

## 🌐 Service Communication & Port Matrix

| Service | Port | Protocol / Type | Storage / Broker | Key Route / Predicate | Description |
| :--- | :---: | :--- | :--- | :--- | :--- |
| [**`api-gateway`**](./api-gateway/README.md) | `8080` | HTTP / Reactive WebFlux | In-memory token validation | `/api/auth/**`, Actuator | Edge reverse proxy, JWT authentication, identity header propagation. |
| [**`film-service`**](./film-service/README.md) | `8081` | HTTP / Spring MVC | MariaDB (`film_db`) + jOOQ | `/api/films/**`, `/api/actors/**` | Film catalog, actor filmography, title search, 1-based pagination. |
| [**`rental-service`**](./rental-service/README.md) | `8082` | HTTP / Spring MVC + AMQP | MariaDB (`rental_db`) + jOOQ | `/api/rentals/**` | Rental transactions, inventory availability, returns, RabbitMQ event producer. |
| [**`customer-service`**](./customer-service/README.md) | `8083` | HTTP / Spring MVC | MariaDB (`customer_db`) + jOOQ | `/api/customers/**` | Customer profiles, address mapping, inter-service active rental queries. |
| [**`notification-service`**](./notification-service/README.md) | `8084` | HTTP / Spring MVC + AMQP | In-Memory (`ConcurrentLinkedDeque`) | `/api/notifications/**` | RabbitMQ event consumer, simulated email dispatcher, queryable notification store. |
| [**`common-config`**](./common-config/README.md) | *N/A* | Java Shared Library | Classpath Auto-Configuration | *N/A (Shared Library)* | Shared 1-based pagination resolver, fail-fast `@PostConstruct`, jOOQ & OpenAPI beans. |

---

## 📁 Module Quick-Reference Index

Below is the directory index of all 6 modules within the multi-module project. Each module is independently documented with dedicated architectural guides, API specifications, and test instructions:

| Module Directory | Type | Port | Database / State | Key Responsibilities | Detailed Documentation |
| :--- | :--- | :---: | :--- | :--- | :---: |
| [`api-gateway`](./api-gateway) | Spring Cloud Gateway (WebFlux) | `8080` | Stateless (In-Memory Auth) | Edge reverse proxy, JWT Bearer verification (`order = -100`), identity header propagation (`X-User-Subject`, `X-User-Roles`), Actuator route management. | [**Read API Gateway Guide ➔**](./api-gateway/README.md) |
| [`film-service`](./film-service) | Domain Microservice (Spring MVC) | `8081` | MariaDB (`film_db`) | Film catalog browsing, actor filmographies, case-insensitive substring title search, 1-based pagination, Liquibase migrations, type-safe jOOQ queries. | [**Read Film Service Guide ➔**](./film-service/README.md) |
| [`rental-service`](./rental-service) | Domain Microservice (Spring MVC) | `8082` | MariaDB (`rental_db`) | Rental lifecycle (rent, return), double-rental inventory validation, customer rental history, RabbitMQ "fat event" producer with `@TransactionalEventListener(AFTER_COMMIT)`. | [**Read Rental Service Guide ➔**](./rental-service/README.md) |
| [`customer-service`](./customer-service) | Domain Microservice (Spring MVC) | `8083` | MariaDB (`customer_db`) | Customer profile management, registration, address hierarchy mapping (`country` ➔ `city` ➔ `address`), synchronous inter-service active rental lookups via `RestClient`. | [**Read Customer Service Guide ➔**](./customer-service/README.md) |
| [`notification-service`](./notification-service) | Event Consumer Service (Spring MVC) | `8084` | In-Memory (`ConcurrentLinkedDeque`) | Consumes `rental.created` and `rental.returned` events from RabbitMQ, formats simulated email logs without runtime HTTP calls, serves paginated notification history. | [**Read Notification Service Guide ➔**](./notification-service/README.md) |
| [`common-config`](./common-config) | Shared Auto-Configuration Library | *N/A* | Library (No Port) | Auto-configures `ValidatingPageableResolver` (1-based pagination), fail-fast startup property validator (`@PostConstruct`), SpringDoc OpenAPI customizers, and jOOQ settings. | [**Read Common Config Guide ➔**](./common-config/README.md) |

---

## 💡 Key Architectural Highlights & Engineering Patterns

### 1. Database-per-Service Isolation & Compile-Time Type-Safe SQL (jOOQ)
* **Zero Database Coupling**: `film-service`, `rental-service`, and `customer-service` maintain strict physical database autonomy with dedicated MariaDB schemas (`film_db`, `rental_db`, `customer_db`). Cross-database foreign keys and joins are strictly prohibited.
* **Type-Safe DSL Queries**: jOOQ replaces error-prone string SQL and reflection-heavy ORM layers with compile-time verified Java DSL queries generated directly from database schemas. Schema changes that break queries are caught immediately at compile time.
* **Version-Controlled Liquibase Migrations**: Schema creation, table definitions, and initial seed datasets are managed via declarative Liquibase changelogs that execute automatically upon service startup.

### 2. Resilient Event-Driven Messaging ("Fat Events" over RabbitMQ)
* **Self-Contained Event Envelopes**: When a rental is created or returned, `rental-service` enriches the event payload with complete metadata (`customerEmail`, `filmId`, `filmTitle`) before publishing to the `rental-events` Topic Exchange.
* **Zero Runtime HTTP Downstream Coupling**: `notification-service` consumes these self-contained "fat events" asynchronously from RabbitMQ queues (`notification.rental.created.queue`, `notification.rental.returned.queue`) and processes simulated customer notifications without issuing secondary HTTP calls back to `customer-service` or `film-service`.
* **Transactional Event Decoupling (`AFTER_COMMIT`)**: Internal Spring domain events are published transactionally via `ApplicationEventPublisher`. The `@TransactionalEventListener(phase = AFTER_COMMIT)` ensures messages are dispatched to RabbitMQ **only after** the local MariaDB transaction commits successfully. If database persistence fails or rolls back, no message is published; if the broker is unreachable, database integrity remains preserved.

### 3. Edge Reverse Proxy Security & Context Propagation
* **Single Public Entry Point (`:8080`)**: All external client traffic routes through `api-gateway` built on Spring Cloud Gateway and reactive Spring WebFlux (Netty engine).
* **Stateless Edge Authentication**: A high-precedence `GlobalFilter` (`JwtAuthenticationFilter`, `order = -100`) validates HMAC-SHA256 JWT Bearer tokens statelessly before requests reach downstream services.
* **Header Context Propagation**: Upon token verification, claims are extracted and propagated downstream via standard HTTP headers:
  * `X-User-Subject`: Authenticated username (e.g., `admin`).
  * `X-User-Roles`: User authorization roles (e.g., `ROLE_ADMIN`).
* **Pragmatic Security Scope**: To emphasize distributed architectural design, authentication is bootstrapped with in-memory admin credentials (`admin` / `adminpassword`) via `/api/auth/login`. Whitelisted paths are limited to `/api/auth/login`, `/actuator/health`, and `/actuator/info`.

### 4. Shared Auto-Configuration Library (`common-config`)
* **Plug-and-Play Standardization**: Consuming microservices include `common-config` to automatically inherit shared behavior without `@Import` or `@ComponentScan` boilerplate.
* **Natural 1-Based REST Pagination**: Translates external 1-based page queries (`?page=1`) transparently into internal 0-based Spring Data `Pageable` instances for SQL (`LIMIT / OFFSET`) and in-memory list operations. Rejects invalid boundaries (`page < 1`, sizes outside configured limits) with informative `400 Bad Request` responses before controllers execute.
* **Fail-Fast Startup Validation (`@PostConstruct`)**: Validates pagination property bounds during Spring Boot application boot, terminating startup immediately if invalid configurations are detected.
* **Dynamic OpenAPI / Swagger UI Customizers**: Automatically synchronizes Swagger UI documentation with active 1-based pagination parameter descriptions, minimum limits, and metadata across all services.
* **Optimized jOOQ Configuration**: Preconfigures immutable Java Record mapping and schema-omitted SQL rendering, while conditionally backing off for non-relational services (`notification-service`).
* **Strict Classpath Isolation**: Excluded from `api-gateway` to prevent classpath contamination between the reactive WebFlux gateway and downstream Servlet/MVC microservices.

---

## 🚀 Step-by-Step Local Startup Guide

Follow this guide to launch the entire microservices ecosystem locally.

---

### 1. Prerequisites

Ensure the following tools are installed and operational on your local machine:
* **Java SDK**: Version `17` (LTS)
* **Apache Maven**: Version `3.8+`
* **Docker Desktop**: Required for running the RabbitMQ container
* **MariaDB Server**: Running locally on port `3306` with the following schemas created:
  * `film_db`
  * `rental_db`
  * `customer_db`
  > 💡 *Note: Liquibase will automatically create all tables and apply initial seed data when each microservice boots.*

---

### 2. Start Message Broker (RabbitMQ via Docker Desktop)

Start the RabbitMQ container using either Docker Desktop UI or terminal commands:

#### Option A: Docker Desktop UI
1. Open **Docker Desktop** and navigate to the **Containers** view.
2. Locate the `rabbitmq` container and click **Start (▶)**.

#### Option B: Terminal / Command Line
* Start existing container: `docker start rabbitmq`
* First-time setup only (if container does not exist yet): `docker run -d --name rabbitmq -p 5672:5672 -p 15672:15672 rabbitmq:3-management`
* **AMQP Port**: `5672`
* **Management UI**: [http://localhost:15672](http://localhost:15672) (User: `guest` / Password: `guest`)

---

### 3. Build & Install Shared Dependencies (Root Project)

Before running individual services, build the root project to compile all modules and install the shared `common-config` library into your local Maven cache (`~/.m2`):

#### Option A: Using IntelliJ IDEA Maven Window
1. In the **Maven** tool window, expand the root project (**`movie-rental-microservices`**).
2. Under **Lifecycle**, select **`clean`** and **`install`** (hold `Ctrl` or `Cmd` to select both).
3. Click the **Run Maven Build** icon in the toolbar.

#### Option B: Terminal / CLI
* Execute from the root directory: `mvn clean install`

---

### 4. Recommended Service Startup Order

To allow inter-service dependencies and routes to resolve smoothly, start the microservices in the following recommended order:

1. **Infrastructure**: MariaDB (`:3306`) & RabbitMQ (`:5672`)
2. **Core Domain Services**: `film-service` (`:8081`), `customer-service` (`:8083`)
3. **Transactional Services**: `rental-service` (`:8082`)
4. **Event Consumers**: `notification-service` (`:8084`)
5. **Edge Entry Point**: `api-gateway` (`:8080`)

---

### 5. Launching Services Locally

#### Method A: Using IntelliJ IDEA (Execute Maven Goal)
1. Open the **Maven** tool window on the right sidebar.
2. Click the **Execute Maven Goal** icon (the small `m` icon in the Maven toolbar).
3. In the popup dialog, select the module from the **Project** dropdown (e.g., `film-service`).
4. In the **Command line** field, enter or select `mvn spring-boot:run` and press **Enter** (or click **Execute**).
5. Repeat for each service according to the recommended startup sequence.

#### Method B: Using Terminal / CLI
Open a separate terminal tab for each service and execute:
* Tab 1 (`film-service`): `cd film-service && mvn spring-boot:run`
* Tab 2 (`customer-service`): `cd customer-service && mvn spring-boot:run`
* Tab 3 (`rental-service`): `cd rental-service && mvn spring-boot:run`
* Tab 4 (`notification-service`): `cd notification-service && mvn spring-boot:run`
* Tab 5 (`api-gateway`): `cd api-gateway && mvn spring-boot:run`

---

## 🧪 Testing, Verification & API Exploration

### 1. Running Automated Test Suites

Execute all unit, integration, and reactive slice tests across all 6 modules from the project root:

#### Option A: Using IntelliJ IDEA Maven Window
1. In the **Maven** tool window, expand the root project (**`movie-rental-microservices`**).
2. Under **Lifecycle**, double-click **`test`** (or select **`clean`** and **`test`** and click the **Run Maven Build** icon).

#### Option B: Terminal / CLI
* Execute from the root directory: `mvn test`

---

### 2. Comprehensive Postman API Testing & Edge Security

All public and protected endpoints across all 5 running services—including edge routing through `api-gateway` (`:8080`)—have been verified and tested end-to-end using Postman.

* **Automated Gateway Authentication**: Calling `POST /api/auth/login` on the Gateway automatically captures the returned signed JWT Bearer token into a Postman collection variable (`{{jwt_token}}`) via test scripts, enabling seamless authorization across all private endpoints.
* **Direct & Gateway Routing**: Endpoints have been verified both through edge reverse proxy routing (`http://localhost:8080/api/...` with Bearer tokens) and directly on individual service ports for isolated unit debugging.

---

### 3. End-to-End Gateway Verification Flow (Postman / cURL)

All client traffic is designed to route through the single entry point: **`http://localhost:8080`**.

#### Step 1: Authenticate via API Gateway
Obtain a signed HMAC-SHA256 JWT Bearer token using the bootstrap credentials:

* **Endpoint**: `POST http://localhost:8080/api/auth/login`
* **Request Body**:
  ```json
  {
    "username": "admin",
    "password": "adminpassword"
  }
  ```
* **Sample Response (`200 OK`)**:
  ```json
  {
    "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
    "tokenType": "Bearer",
    "username": "admin",
    "roles": ["ROLE_ADMIN"]
  }
  ```

#### Step 2: Access Protected Downstream Routes
Pass the token in the `Authorization: Bearer <TOKEN>` header when requesting any downstream route through the Gateway:

* **Browse Film Catalog (1-Based Pagination)**:
  ```bash
  curl -H "Authorization: Bearer <JWT_TOKEN>" "http://localhost:8080/api/films?page=1&size=5"
  ```
* **Fetch Customer Profile with Active Rentals**:
  ```bash
  curl -H "Authorization: Bearer <JWT_TOKEN>" "http://localhost:8080/api/customers/1/active-rentals"
  ```
* **Create a New Rental Transaction (Publishes Fat Event to RabbitMQ)**:
  ```bash
  curl -X POST -H "Authorization: Bearer <JWT_TOKEN>" -H "Content-Type: application/json" \
    -d '{"inventoryId": 1, "customerId": 1, "staffId": 1}' \
    "http://localhost:8080/api/rentals"
  ```
* **Verify Simulated Notification Dispatch**:
  ```bash
  curl -H "Authorization: Bearer <JWT_TOKEN>" "http://localhost:8080/api/notifications"
  ```

---

### 4. Interactive Swagger UI & OpenAPI Specifications

Each microservice exposes interactive Swagger UI documentation and OpenAPI specifications when running:

| Microservice | Port | Swagger UI URL | OpenAPI JSON Specification |
| :--- | :---: | :--- | :--- |
| **`film-service`** | `8081` | [http://localhost:8081/swagger-ui.html](http://localhost:8081/swagger-ui.html) | [http://localhost:8081/v3/api-docs](http://localhost:8081/v3/api-docs) |
| **`rental-service`** | `8082` | [http://localhost:8082/swagger-ui.html](http://localhost:8082/swagger-ui.html) | [http://localhost:8082/v3/api-docs](http://localhost:8082/v3/api-docs) |
| **`customer-service`** | `8083` | [http://localhost:8083/swagger-ui.html](http://localhost:8083/swagger-ui.html) | [http://localhost:8083/v3/api-docs](http://localhost:8083/v3/api-docs) |
| **`notification-service`** | `8084` | [http://localhost:8084/swagger-ui.html](http://localhost:8084/swagger-ui.html) | [http://localhost:8084/v3/api-docs](http://localhost:8084/v3/api-docs) |
| **`api-gateway` Actuator** | `8080` | *N/A (Actuator Endpoints)* | [http://localhost:8080/actuator/gateway/routes](http://localhost:8080/actuator/gateway/routes) |

---

## 🗺️ Future Enhancements & Roadmap

The current architecture establishes solid microservices fundamentals (Database-per-Service, Event-Driven Messaging, Type-Safe SQL, and Edge Gateway Security). The roadmap below is categorized by implementation priority and outlines specific engineering use cases:

---

### 🟢 Phase 1: Near-Term Enhancements (Developer Ergonomics & Immediate Value)

#### 1. Developer Tooling & Local Orchestration
* **Multi-Container `docker-compose.yml`**:
  * *Use Case*: **End-to-End System Testing & Demos**. Spins up all 5 Spring Boot services, MariaDB, and RabbitMQ in background containers with a single command (`docker compose up --build`). Best when testing full system integration without opening multiple IDE tabs.
* **IntelliJ Compound Run Configurations**:
  * *Use Case*: **Active Development & In-Depth Debugging**. An IDE run configuration that launches all 5 Spring Boot services in IntelliJ simultaneously. Best when you need to place breakpoints, inspect variables, and hot-reload Java code during feature development (requires Docker Desktop & RabbitMQ running beforehand).
* **Containerized MariaDB Test Profiles (Testcontainers)**:
  * *Use Case*: **Zero-Dependency CI/CD & Automated Testing**. Spins up ephemeral, disposable MariaDB Docker containers solely during `mvn test` execution. Unlike the persistent MariaDB in Docker Compose, test containers are automatically discarded when tests finish, ensuring clean, isolated test runs on any machine.

---

### 🟡 Phase 2: Medium-Term Architectural Evolutions (Identity & Security)

#### 2. Dedicated Authentication & Identity Decoupling (Option 2 Architecture)
* **Dedicated `auth-service` (or Standalone Keycloak IAM)**:
  * *Use Case*: Extract credentials management out of `api-gateway`. Can be implemented either as an in-house Spring Boot `auth-service` (using Spring Authorization Server) or via an external IAM (Keycloak) backed by a dedicated credentials schema (`users`, `roles`, `password_hash`).
* **Decoupled Auth Identity vs. Customer Domain**:
  * *Use Case*: Clean separation of concerns where identity/credentials (`auth_user_id`, `email`, `password_hash`, `roles`) remain strictly segregated from business customer profiles (`customer_id`, `auth_user_id`, address hierarchy, rental history) in `customer-service`.
* **Distributed Token Revocation (Redis Blocklist)**:
  * *Use Case*: **Server-Side Token Invalidation**. While client-side logout drops the token locally, adding a Redis blocklist allows the Gateway to reject compromised or logged-out tokens immediately prior to natural expiration.

#### Target Identity & Gateway Authentication Flow:

<pre>
[ 1. Login Request Flow ]
  Client (Postman / Web UI)
      ├──▶ POST http://localhost:8080/api/auth/login
      ▼
  [ API GATEWAY :8080 ] (Public Route - Bypasses JWT Inspection)
      ├──▶ Forwards Login Request
      ▼
  [ auth-service / Keycloak :8085 ]
      ├──▶ Verifies credentials in auth_db
      ├──▶ Generates signed HMAC/RSA JWT Bearer Token
      ▼
  Client receives: { "token": "eyJhbGciOiJIUzI1Ni..." }

[ 2. Protected Microservice Request Flow ]
  Client (Sends: Authorization: Bearer &lt;TOKEN&gt;)
      ├──▶ GET http://localhost:8080/api/films
      ▼
  [ API GATEWAY :8080 ]
      ├──▶ Validates JWT signature (OAuth2 Resource Server)
      ├──▶ Injects: X-User-Subject: admin
      ├──▶ Injects: X-User-Roles: ROLE_ADMIN
      ▼
  [ film-service :8081 ] (Receives routed request with user identity)
</pre>

---

### 🔵 Phase 3: Long-Term Enterprise Scalability (Resilience & Observability)

#### 3. Distributed Resilience & Fault Tolerance
* **Circuit Breakers & Rate Limiting (Resilience4j)**:
  * *Use Case*: **Fault Isolation & Anti-Spam Protection**. Protects `api-gateway` from traffic spikes via rate limiting and trips circuit breakers when a downstream service is unresponsive, returning fast, graceful fallbacks instead of letting connection pools freeze.
* **Dead Letter Queue (DLQ)**:
  * *Use Case*: **Handling Poison Pills & Malformed Messages**. When an unexpected error or corrupted payload causes a message to fail consumption repeatedly in `notification-service`, RabbitMQ routes it to a Dead Letter Exchange (`notification.rental.dlq`) for safe developer inspection without blocking the main event queue or crashing consumers.

#### 4. Distributed Observability
* **Distributed Tracing (OpenTelemetry & Micrometer)**:
  * *Use Case*: **Cross-Service Latency & Error Diagnosis**. Injects a shared correlation ID header (`traceId`) across HTTP REST calls and RabbitMQ event headers, allowing developers to trace the exact path and timing of a single user request across all 5 services in centralized dashboards.