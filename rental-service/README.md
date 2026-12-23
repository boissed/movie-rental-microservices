# Rental Service

A Spring Boot microservice responsible for handling rental transactions, processing film returns, managing customer rental history, enriching rental records with film and customer metadata, and publishing self-contained domain events ("fat events") to RabbitMQ using **JOOQ**, **Liquibase**, **Spring RestClient**, and transactional event listeners over an isolated **rental_db** MariaDB database.

---

##  Features

* **Database-per-Service Isolation**: Completely decoupled from other services with its own dedicated database (`rental_db`).
* **Automated Database Migrations**: Uses **Liquibase** for version-controlled schema evolution and seed data (`inventory`, `rental`).
* **Inter-Service Data Enrichment**: Integrates with `film-service` (`FilmClient`) and `customer-service` (`CustomerClient`) via synchronous **Spring `RestClient`** to enrich rental payloads and events.
* **Transactional Event Decoupling (`AFTER_COMMIT`)**: Publishes internal domain events via Spring's `ApplicationEventPublisher`. The `@TransactionalEventListener(phase = AFTER_COMMIT)` in `RentalEventPublisher` ensures messages are sent to RabbitMQ **only after** the MariaDB database transaction commits successfully, protecting the database from broker outages and eliminating dual-write inconsistencies.
* **Enriched Domain Events ("Fat Events")**: Publishes self-contained `rental.created` and `rental.returned` events to RabbitMQ with complete customer and film context (`customerEmail`, `filmId`, `filmTitle`), eliminating downstream lookup overhead for consumers like `notification-service`.
* **Inventory Availability Enforcement**: Prevents double-rentals by checking active rental return status before confirming new transactions.
* **Customer Rental History with 1-Based Pagination**: Fetch customer rental history with customizable page number, page size, and dynamic sorting.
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
app.services.customer-service.url=http://localhost:8083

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

## ️ Inter-Service Architecture (`RestClient` & Event Flow)

To maintain clean database boundaries, `rental_db` stores `inventory` (with `film_id`) and `rental` records, but does not duplicate customer profiles or film metadata. Downstream metadata is fetched on demand via synchronous HTTP communication:

```
Client (Postman / customer-service / UI)
                 │
                 ▼
       [ rental-service ] (Port 8082)
  1. Executes SQL join (`RENTAL` ⨝ `INVENTORY`) to retrieve rentals and associated `film_id`.
  2. Resolves film metadata via `FilmClient` (HTTP GET http://localhost:8081/api/films/{filmId}).
  3. Resolves customer email via `CustomerClient` (HTTP GET http://localhost:8083/api/customers/{customerId}).
                 │
                 ├──────────────────────────────┐
                 ▼                              ▼
      [ HTTP Response to Caller ]    [ MariaDB Transaction COMMITS ]
     Returns enriched RentalDto                 │
     { rentalId, filmTitle, ... }               ▼
                                     [ @TransactionalEventListener ]
                                          (phase = AFTER_COMMIT)
                                                │
                                                ▼
                                    [ RabbitMQ Topic Exchange ]
                                    Publishes Enriched "Fat Event"
                                    (rental.created / rental.returned)
                                    { customerEmail, filmTitle, ... }
                                                │
                                                ▼
                                    [ notification-service ] (Port 8084)
                                    Consumes self-contained event without
                                    making extra downstream HTTP calls!
```

---

### Client Classes Responsibilities & Extensibility

* **`RestClientConfig`**:
  * *Where it is used*: Application startup configuration class.
  * *What it does*: Configures named `RestClient` beans (`filmServiceClient`, `customerServiceClient`) using Spring Boot's auto-configured builder and binds their respective service base URLs.
  * *How it changes for new calls*:
    * For another call to `film-service` or `customer-service`: **No change** (reuses existing bean).
    * For a call to a *different* service (e.g. `staff-service`): Add a new `@Bean` with that service's base URL.

* **`FilmClient` & `CustomerClient`**:
  * *Where they are used*: Injected into `RentalService` to execute HTTP calls to downstream services.
  * *What they do*: Send HTTP requests, catch HTTP errors / 404s, and deserialize payloads into tolerant DTO records (`FilmResponse`, `CustomerResponse`).
  * *How they change for new calls*: Add a new method inside the respective client class for new endpoint paths.

* **`FilmResponse` & `CustomerResponse`**:
  * *Where they are used*: Return types inside client classes and mapped by `RentalService`.
  * *What they do*: DTO records modeling the exact subset of metadata needed by `rental-service`, annotated with `@JsonIgnoreProperties(ignoreUnknown = true)` for resilient forward/backward compatibility.

---

### Exception & Transactional Event Propagation Flow

```
[ Client / Postman ]
         │  1. POST /api/rentals OR PUT /api/rentals/{id}/return
         ▼
[ RentalController ]
         │  2. Calls RentalService.createRental / processReturn (@Transactional)
         ▼
[ RentalService ]
         │  3. Persists transaction to rental_db
         │  4. Calls FilmClient.getFilmById(filmId) & CustomerClient.getCustomerById(customerId)
         ▼
[ FilmClient / CustomerClient (RestClient) ]
         │  5. HTTP GET to film-service (8081) / customer-service (8083)
         │     ├─ 200 OK ──────────▶ Extracts film title / customer email ──▶ Populates Fat Event
         │     ├─ 404 NOT FOUND ────▶ Logs info & returns Optional.empty() ──▶ Sets null in Fat Event
         │     └─ 4xx/5xx/Timeout ──▶ Logs error & returns Optional.empty() ──▶ Resilient fallback
         ▼
[ RentalService ]
         │  6. Calls eventPublisher.publishEvent(event) (Spring Internal Event Bus)
         │  7. Database transaction COMMITS successfully ✅
         ▼
[ RentalEventPublisher (@TransactionalEventListener) ]
         │  8. AFTER_COMMIT triggers: Sends event to RabbitMQ (rental-events exchange)
         │     └─ If broker is offline: Logs error without rolling back already committed DB data!
         ▼
[ Client / Postman ]
            9. Receives: 201 CREATED / 200 OK (Transaction confirmed)
```

---

### Downstream Integration Resilience Design

| Downstream Response | Internal Behavior in `rental-service` | Event / Client Result |
|---|---|---|
| `200 OK` (with metadata) | Deserializes JSON, extracts `filmTitle` / `email` | Event published with complete metadata |
| `404 NOT FOUND` | Metadata not found in downstream database | Event published with `filmTitle: null` / `customerEmail: null` |
| `400 BAD REQUEST` | Downstream rejected internal request | Graceful fallback, operation succeeds |
| `500 INTERNAL SERVER ERROR` | Downstream service crashed | Graceful fallback, operation succeeds |
| Connection Refused / Timeout | Downstream service is offline / unreachable | Graceful fallback, operation succeeds |

> 🛡️ **Resilience Guarantee**: Downstream metadata lookups are **non-blocking**. If `customer-service` or `film-service` is temporarily offline, `rental-service` still successfully commits the rental transaction to `rental_db` and publishes the event rather than failing the customer's checkout!

---

## ️ Infrastructure & Prerequisites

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

##  API Endpoints

### 1. Create a New Rental
Creates a new rental record for available inventory, enriches it with film metadata from `film-service`, resolves `customerEmail` from `customer-service`, commits the database transaction, and triggers the `rental.created` event to RabbitMQ.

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
Marks an active rental as returned by setting the return date, resolves film and customer details, commits the database update, and triggers the `rental.returned` event to RabbitMQ.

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
  "customerEmail": "MARY.SMITH@sakilacustomer.org",
  "inventoryId": 1,
  "filmId": 1,
  "filmTitle": "ACADEMY DINOSAUR",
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

##  RabbitMQ Event Contracts ("Fat Events")

Events are published to the `TopicExchange` **`rental-events`**.

### 1. `rental.created`
> Published immediately after a new rental transaction successfully commits in `rental_db`.

* **Exchange**: `rental-events`
* **Routing Key**: `rental.created`
* **Payload (`RentalEventDto`)**:
```json
{
  "rentalId": 16051,
  "customerId": 1,
  "customerEmail": "MARY.SMITH@sakilacustomer.org",
  "inventoryId": 1,
  "filmId": 1,
  "filmTitle": "ACADEMY DINOSAUR",
  "staffId": 1,
  "rentalDate": "2026-08-31T16:22:20"
}
```

### 2. `rental.returned`
> Published immediately after a rented film return update successfully commits in `rental_db`.

* **Exchange**: `rental-events`
* **Routing Key**: `rental.returned`
* **Payload (`RentalReturnEventDto`)**:
```json
{
  "rentalId": 16051,
  "customerId": 1,
  "customerEmail": "MARY.SMITH@sakilacustomer.org",
  "inventoryId": 1,
  "filmId": 1,
  "filmTitle": "ACADEMY DINOSAUR",
  "returnDate": "2026-08-31T16:35:00"
}
```

---

##  Swagger / OpenAPI Documentation

Once the service is running, explore and test the endpoints via Swagger UI:

* **Swagger UI**: [http://localhost:8082/swagger-ui.html](http://localhost:8082/swagger-ui.html)
* **OpenAPI Specs**: [http://localhost:8082/v3/api-docs](http://localhost:8082/v3/api-docs)

---

##  API Testing & Prerequisites

### Prerequisites for End-to-End Testing (Postman)
Because `rental-service` enriches metadata from downstream services and publishes events, ensure the following components are running:

| Component | Port | Role in Rental Flow |
|---|---|---|
| **`rental-service`** | `8082` | Primary entry point (manages `rental_db`, rentals, and returns) |
| **`film-service`** | `8081` | Provides film titles and metadata (called by `FilmClient`) |
| **`customer-service`** | `8083` | Provides customer emails (called by `CustomerClient`) |
| **RabbitMQ** | `5672` / `15672` | Receives asynchronous `rental.created` and `rental.returned` fat events |

---

## ️ How to Run & Build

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