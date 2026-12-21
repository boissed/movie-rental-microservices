# Rental Service

A Spring Boot microservice responsible for handling rental transactions, processing film returns, managing customer rental history, enriching rental records with film titles from **film-service**, and publishing event notifications to RabbitMQ using **JOOQ**, **Liquibase**, and **Spring RestClient** over an isolated **rental_db** MariaDB database.

---

## 🚀 Features

* **Database-per-Service Isolation**: Completely decoupled from other services with its own dedicated database (`rental_db`).
* **Automated Database Migrations**: Uses **Liquibase** for version-controlled schema evolution and seed data (`inventory`, `rental`).
* **Inter-Service Data Enrichment**: Integrates with `film-service` via synchronous **Spring `RestClient`** (`FilmClient`) to enrich rental payloads with `filmId` and `filmTitle`.
* **Inventory Availability Enforcement**: Prevents double-rentals by checking active rental return status before confirming new transactions.
* **Customer Rental History with 1-Based Pagination**: Fetch customer rental history with customizable page number, page size, and dynamic sorting.
* **Event-Driven Messaging (RabbitMQ)**: Publishes `rental.created` and `rental.returned` events to a dedicated topic exchange.
* **Type-Safe SQL via JOOQ**: DSL queries with compile-time safety across `rental` and `inventory`.
* **Consistent 64-bit Identifiers**: Standardized on `Long` for all entity and relational identifiers (`rentalId`, `customerId`, `filmId`, `inventoryId`, `staffId`).
* **API Documentation**: Interactive Swagger/OpenAPI documentation.

---

## ⚙️ Configuration & Port

* **Default Port**: `8082`
* **Database**: MariaDB (`rental_db` schema)
* **Tables Owned**: `inventory`, `rental`
* **Database Migration**: Liquibase (`src/main/resources/db/changelog/db.changelog-master.yaml`)

### Key Properties (`application.properties`)
```properties
server.port=8082
spring.application.name=rental-service

# Database Configuration
spring.datasource.url=jdbc:mariadb://localhost:3306/rental_db
spring.datasource.username=spring_user
spring.datasource.password=your_password
spring.datasource.driver-class-name=org.mariadb.jdbc.Driver

# Liquibase Settings
spring.liquibase.change-log=classpath:db/changelog/db.changelog-master.yaml
spring.liquibase.enabled=true

# Inter-Service Communication
app.services.film-service.url=http://localhost:8081

# RabbitMQ Configuration
spring.rabbitmq.host=localhost
spring.rabbitmq.port=5672
spring.rabbitmq.username=guest
spring.rabbitmq.password=guest

app.rabbitmq.exchange=rental-events
app.rabbitmq.routing-key.rental-created=rental.created
app.rabbitmq.routing-key.rental-returned=rental.returned

# Pagination Settings
app.pagination.min-page-size=1
app.pagination.max-page-size=100
app.pagination.default-page-size=20
app.pagination.default-sort-property=rentalId
app.pagination.default-sort-direction=ASC
```

---

## 🏗️ Inter-Service Architecture (`RestClient`)

To maintain clean database boundaries, `rental_db` stores `inventory` (with `film_id`) and `rental` records, but does not duplicate film metadata (titles, descriptions, ratings). Film details are fetched on demand via synchronous HTTP communication:

```
Client (Postman / customer-service / UI)
                 │
                 ▼
       [ rental-service ] (Port 8082)
  1. Executes SQL join (`RENTAL` ⨝ `INVENTORY`) to retrieve rentals and associated `film_id`.
  2. Calls `FilmClient` (Spring 6 `RestClient`).
                 │
                 ▼ (HTTP GET http://localhost:8081/api/films/{filmId})
        [ film-service ] (Port 8081)
  3. Returns film details (`FilmWithActorsDTO`).
                 │
                 ▼
       [ rental-service ]
  4. Tolerant Reader (`FilmResponse`) maps `filmTitle` and safely ignores extraneous upstream fields (e.g. `actors`).
  5. Enriches and returns `RentalDto` / `PagedResponse<RentalDto>` to the caller.
```

---

### Client Classes Responsibilities & Extensibility

* **`RestClientConfig`**:
  * *Where it is used*: Application startup configuration class.
  * *What it does*: Configures the `RestClient` bean using Spring Boot's builder and binds the `app.services.film-service.url` base URL.
  * *How it changes for new calls*:
    * For another call to `film-service`: **No change** (reuses the same bean).
    * For a call to a *different* service (e.g. `staff-service`): Add a new `@Bean` (e.g., `staffServiceClient`) with that service's base URL.

* **`FilmClient`**:
  * *Where it is used*: Injected into `RentalService` to execute HTTP calls to `film-service`.
  * *What it does*: Sends HTTP requests, catches HTTP errors / 404s, and deserializes the film payload into `FilmResponse`.
  * *How it changes for new calls*:
    * For another call to `film-service`: **Add a new method** inside `FilmClient` (e.g., `searchFilms(...)`).
    * For a call to a *different* service: Create a **new Client class** (e.g., `CustomerClient`).

* **`FilmResponse`**:
  * *Where it is used*: Return type inside `FilmClient` and mapped by `RentalService`.
  * *What it does*: DTO record modeling the subset of film metadata needed by `rental-service`, annotated with `@JsonIgnoreProperties(ignoreUnknown = true)` for resilient forward/backward compatibility.
  * *How it changes for new calls*: Add a **new DTO record** whenever a new endpoint returns a distinct JSON response schema.

---

### Exception & Error Propagation Flow

```
[ Client / Postman / customer-service ]
           │  1. GET /api/rentals/customer/{customerId}
           ▼
[ RentalController ]
           │  2. Calls RentalService.getCustomerRentalHistory(customerId, pageable)
           ▼
[ RentalService ]
           │  3. Validates customerId > 0 (throws IllegalArgumentException if invalid)
           │  4. Fetches rentals from rentalRepository (joined with inventory for filmId)
           │  5. Iterates through rentals and calls FilmClient.getFilmById(filmId)
           ▼
[ FilmClient (RestClient) ]
           │  6. HTTP GET http://localhost:8081/api/films/{filmId}
           │     ├─ 200 OK ──────────▶ Extracts film title ─────────▶ Enriches RentalDto with filmTitle
           │     ├─ 404 NOT FOUND ────▶ Logs info & returns empty ──▶ Enriches RentalDto with null filmTitle
           │     └─ 4xx / 5xx / Timeout ──▶ Logs error & returns empty ──▶ Graceful fallback (preserves rental history)
           ▼
[ RentalController ]
           │  7. Returns 200 OK with PagedResponse<RentalDto>
           ▼
[ Client / Postman ]
              8. Receives: 200 OK (Enriched rental history)
```

---

### `film-service` Integration Error Handling

| Response from `film-service` (Downstream) | Internal Behavior in `rental-service` | Response Sent to Client / Caller |
|---|---|---|
| `200 OK` (with film details) | Deserializes `FilmResponse`, sets `filmTitle` | `200 OK` (Rental with resolved `filmTitle`) |
| `404 NOT FOUND` | Film record not found in `film_db` | `200 OK` (Rental with `filmTitle: null`) |
| `400 BAD REQUEST` | Downstream rejected internal request | `200 OK` (Graceful fallback, `filmTitle: null`) |
| `500 INTERNAL SERVER ERROR` | Downstream service crashed or had database error | `200 OK` (Graceful fallback, `filmTitle: null`) |
| Connection Refused / Timeout | Downstream service is offline / unreachable | `200 OK` (Graceful fallback, `filmTitle: null`) |

### Criticality & Resilience Design
* **Read-Side Enrichment (`GET` rental history / film title lookup):** Non-blocking and resilient. If `film-service` is temporarily down, `rental-service` does **not** fail the entire request; it gracefully serves the rental transaction with `filmTitle: null`.
* **Write Operations (`POST /api/rentals`):** Creates the rental transaction and publishes the `rental.created` event regardless of downstream film enrichment status.

---

## 🛠️ Infrastructure & Prerequisites

### 1. MariaDB (Isolated Rental Database)
* **Port**: `3306`
* **Database**: `rental_db`
* **Tables Owned**: `inventory`, `rental`

### 2. RabbitMQ (Docker)

> **Important**: **Docker Desktop must be running** on your system for both Docker Desktop UI and CLI commands inside IntelliJ to work.

#### Option A: Managing via Docker Desktop UI
* Open **Docker Desktop** ➔ Go to **Containers**.
* Locate the `rabbitmq` container and click the **Start (▶)** or **Stop (⏹)** button.

#### Option B: Managing via IntelliJ Terminal (CLI)
```bash
# Start the existing RabbitMQ container
docker start rabbitmq

# Stop the container
docker stop rabbitmq

# View RabbitMQ logs
docker logs -f rabbitmq
```

*(First time setup only, if container does not exist yet)*:
```bash
docker run -d --name rabbitmq -p 5672:5672 -p 15672:15672 rabbitmq:3-management
```

* **AMQP Port**: `5672`
* **Management UI**: [http://localhost:15672](http://localhost:15672)
* **Default Credentials**: Username `guest` / Password `guest`

---

## 📡 API Endpoints

### 1. Create a New Rental
Creates a new rental record for available inventory, enriches it with film metadata from `film-service`, and publishes a `rental.created` event to RabbitMQ.

* **URL**: `POST /api/rentals`
* **Headers**: `Content-Type: application/json`
* **Example Request**:
```bash
curl -X POST http://localhost:8082/api/rentals \
  -H "Content-Type: application/json" \
  -d '{
    "inventoryId": 1,
    "customerId": 1,
    "staffId": 1
  }'
```
* **Sample Response (`201 Created`)**:
```json
{
  "rentalId": 16051,
  "rentalDate": "2026-08-31T16:22:20",
  "inventoryId": 1,
  "filmId": 1,
  "filmTitle": "ACADEMY DINOSAUR",
  "customerId": 1,
  "returnDate": null,
  "staffId": 1
}
```

---

### 2. Process a Rental Return
Marks an active rental as returned by setting the return date and publishes a `rental.returned` event to RabbitMQ.

* **URL**: `PUT /api/rentals/{id}/return`
* **Example Request**:
```bash
curl -X PUT http://localhost:8082/api/rentals/16051/return
```
* **Sample Response (`200 OK`)**:
```json
{
  "rentalId": 16051,
  "customerId": 1,
  "inventoryId": 1,
  "returnDate": "2026-08-31T16:35:00"
}
```

---

### 3. Get Customer Rental History (Paginated)
Fetches paginated rental records associated with a specific customer, enriched with `filmId` and `filmTitle` via `film-service`. Uses **1-based** page indexing.

* **URL**: `GET /api/rentals/customer/{customerId}`
* **Query Parameters**:
    * `page` (optional, default: `1`, minimum: `1`): Page number (1-based index).
    * `size` (optional, default: `20`, min: `1`, max: `100`): Items per page.
    * `sort` (optional, default: `rentalId,asc`): Sorting criteria (`property,(asc|desc)`).  
      *Supported sort fields*: `rentalId`, `rentalDate`, `returnDate`, `inventoryId`, `filmId`, `customerId`, `staffId`.
* **Example Request**:
```bash
curl "http://localhost:8082/api/rentals/customer/1?page=1&size=2&sort=rentalDate,desc"
```
* **Sample Response (`200 OK`)**:
```json
{
  "data": [
    {
      "rentalId": 16051,
      "rentalDate": "2026-08-31T16:22:20",
      "inventoryId": 1,
      "filmId": 1,
      "filmTitle": "ACADEMY DINOSAUR",
      "customerId": 1,
      "returnDate": "2026-08-31T16:35:00",
      "staffId": 1
    },
    {
      "rentalId": 15000,
      "rentalDate": "2026-08-15T10:15:00",
      "inventoryId": 45,
      "filmId": 10,
      "filmTitle": "ALADDIN CALENDAR",
      "customerId": 1,
      "returnDate": "2026-08-18T12:00:00",
      "staffId": 2
    }
  ],
  "pagination": {
    "page": 1,
    "size": 2,
    "total": 32,
    "totalPages": 16
  }
}
```

---

## 📨 RabbitMQ Event Contracts

Events are published to the `TopicExchange` **`rental-events`**.

### 1. `rental.created`
> Published immediately after a new rental transaction is created.

* **Exchange**: `rental-events`
* **Routing Key**: `rental.created`
* **Payload (`RentalEventDto`)**:
```json
{
  "rentalId": 16051,
  "customerId": 1,
  "inventoryId": 1,
  "staffId": 1,
  "rentalDate": "2026-08-31T16:22:20"
}
```

### 2. `rental.returned`
> Published immediately after a rented film is marked as returned.

* **Exchange**: `rental-events`
* **Routing Key**: `rental.returned`
* **Payload (`RentalReturnEventDto`)**:
```json
{
  "rentalId": 16051,
  "customerId": 1,
  "inventoryId": 1,
  "returnDate": "2026-08-31T16:35:00"
}
```

---

## 📖 Swagger / OpenAPI Documentation

Once the service is running, explore and test the endpoints via Swagger UI:

* **Swagger UI**: [http://localhost:8082/swagger-ui.html](http://localhost:8082/swagger-ui.html)
* **OpenAPI Specs**: [http://localhost:8082/v3/api-docs](http://localhost:8082/v3/api-docs)

---

## 🧪 API Testing & Prerequisites

### Prerequisites for End-to-End Testing (Postman)
Because `rental-service` enriches metadata from downstream services and publishes events, ensure the following are running:

| Component | Port | Role in Rental Flow |
|---|---|---|
| **`rental-service`** | `8082` | Primary entry point (manages `rental_db`, rentals, and returns) |
| **`film-service`** | `8081` | Provides film titles and metadata (called by `FilmClient`) |
| **RabbitMQ** | `5672` / `15672` | Receives asynchronous `rental.created` and `rental.returned` events |

---

## 🛠️ How to Run & Build

```bash
# 1. Start RabbitMQ (Docker Desktop must be running)
docker start rabbitmq

# 2. Generate JOOQ metamodel classes against rental_db
mvn jooq-codegen:generate

# 3. Run tests
mvn test

# 4. Start the service locally (Liquibase will auto-migrate schema on boot)
mvn spring-boot:run
```