# Customer Service

A Spring Boot microservice responsible for managing customer profiles, customer registration, address details, and tracking active customer rentals using **JOOQ**, **Liquibase**, and **Spring RestClient** over an isolated **customer_db** MariaDB database.

---

##  Features

* **Database-per-Service Isolation**: Completely decoupled from other services with its own dedicated database (`customer_db`).
* **Automated Database Migrations**: Uses **Liquibase** for version-controlled schema evolution (`country`, `city`, `address`, `customer`).
* **Customer Catalog with 1-Based Pagination**: Fetch customer profiles with customizable page number, page size, and dynamic sorting.
* **Full Customer Profile & Address Lookup**: Comprehensive customer details joined with their address, city, and country.
* **Customer Registration**: Transactional creation of customer profiles and associated address entities.
* **Inter-Service Active Rentals Lookup**: Integrates with `rental-service` via synchronous **Spring `RestClient`** to retrieve customer rentals.
* **Type-Safe SQL via JOOQ**: DSL queries with compile-time safety across `customer`, `address`, `city`, and `country`.
* **API Documentation**: Interactive Swagger/OpenAPI documentation.

---

## ⚙️ Configuration & Port

* **Default Port**: `8083`
* **Database**: MariaDB (`customer_db` schema)
* **Tables Owned**: `customer`, `address`, `city`, `country`
* **Database Migration**: Liquibase (`src/main/resources/db/changelog/db.changelog-master.yaml`)

### Key Properties (`application.properties`)
```properties
server.port=8083
spring.application.name=customer-service

# Database Configuration
spring.datasource.url=jdbc:mariadb://localhost:3306/customer_db
spring.datasource.username=spring_user
spring.datasource.password=your_password
spring.datasource.driver-class-name=org.mariadb.jdbc.Driver

# Liquibase Settings
spring.liquibase.change-log=classpath:db/changelog/db.changelog-master.yaml
spring.liquibase.enabled=true

# Inter-Service Communication
app.services.rental-service.url=http://localhost:8082

# Pagination Settings
app.pagination.min-page-size=1
app.pagination.max-page-size=100
app.pagination.default-page-size=20
app.pagination.default-sort-property=customerId
app.pagination.default-sort-direction=ASC
```

---

## ️ Inter-Service Architecture (`RestClient`)

To maintain clean database boundaries, `customer-service` never queries rental or inventory tables directly. Active rentals are fetched via inter-service HTTP communication:

```
Client (Postman/UI)
        │
        ▼
[ customer-service ] (Port 8083)
  1. Validates customer exists in `customer_db` (throws 404 if missing).
  2. Calls `RentalClient` (Spring 6 `RestClient`).
        │
        ▼ (HTTP GET http://localhost:8082/api/rentals/customer/{id})
[ rental-service ] (Port 8082)
  3. Returns customer rentals payload (enriched with film metadata from film-service).
        │
        ▼
[ customer-service ]
  4. Filters for active items (`returnDate == null`).
  5. Returns `List<ActiveRentalDto>` to the caller.
```

---

### Client Classes Responsibilities & Extensibility

* **`RestClientConfig`**:
  * *Where it is used*: Application startup configuration class.
  * *What it does*: Configures the `RestClient` bean using Spring Boot's builder and binds the `app.services.rental-service.url` base URL.
  * *How it changes for new calls*:
    * For another call to `rental-service`: **No change** (reuses the same bean).
    * For a call to a *different* service (e.g. `film-service`): Add a new `@Bean` (e.g., `filmServiceClient`) with that service's base URL.

* **`RentalClient`**:
  * *Where it is used*: Injected into `CustomerService` to execute HTTP calls to `rental-service`.
  * *What it does*: Sends HTTP requests, catches HTTP errors, and deserializes the paginated response envelope (`PagedRentalResponse`).
  * *How it changes for new calls*:
    * For another call to `rental-service`: **Add a new method** inside `RentalClient` (e.g., `getRentalHistory(...)`).
    * For a call to a *different* service: Create a **new Client class** (e.g., `FilmClient`).

* **`PagedRentalResponse` & `RentalItemResponse`**:
  * *Where they are used*: Return types inside `RentalClient` and mapped by `CustomerService`.
  * *What they do*: DTO records modeling the paginated envelope and item schema received from `rental-service`.
  * *How they change for new calls*: Add a **new DTO record** whenever a new endpoint returns a distinct JSON response schema.

---

### Exception & Error Propagation Flow

```
[ Client / Postman ]
       │  1. GET /api/customers/{id}/active-rentals
       ▼
[ CustomerController ]
       │  2. Calls CustomerService.getActiveRentalsByCustomerId({id})
       ▼
[ CustomerService ]
       │  3. customerRepository.existsById({id})
       │     └─ If false ──▶ Throws ResourceNotFoundException ──▶ Handled as 404 NOT FOUND
       │  4. If true ──▶ Calls RentalClient.getRentalsByCustomerId({id})
       ▼
[ RentalClient (RestClient) ]
       │  5. HTTP GET http://localhost:8082/api/rentals/customer/{id}
       │     ├─ 200 OK ──────────▶ Deserializes items ──▶ Filters returnDate == null ──▶ 200 OK to Client
       │     ├─ 404 NOT FOUND ────▶ Caught & handled as empty rental history ──────────▶ 200 OK ([]) to Client
       │     └─ 4xx / 5xx / Timeout ──▶ Caught & wrapped in RuntimeException
       ▼
[ GlobalExceptionHandler ]
       │  6. Intercepts RuntimeException via @ExceptionHandler(Exception.class)
       ▼
[ Client / Postman ]
          7. Receives: 500 INTERNAL SERVER ERROR ("Unable to retrieve rental information...")
```

---

### `rental-service` Integration Error Handling

| Response from `rental-service` (Downstream) | Internal Behavior in `customer-service` | Response Sent to Client / Postman |
|---|---|---|
| `200 OK` (with active rentals) | Deserializes JSON, filters active items (`returnDate == null`) | `200 OK` (List of active rentals) |
| `200 OK` (empty `[]`) | Deserializes empty list | `200 OK` (`[]`) |
| `404 NOT FOUND` | Customer exists, but has no rental records | `200 OK` (`[]` empty list) |
| `400 BAD REQUEST` | Downstream rejected internal request | `500 INTERNAL SERVER ERROR` |
| `500 INTERNAL SERVER ERROR` | Downstream service crashed or had database error | `500 INTERNAL SERVER ERROR` |
| Connection Refused / Timeout | Downstream service is offline / unreachable | `500 INTERNAL SERVER ERROR` |

### Criticality & Resilience Design
* **Query / Read Calls (`GET` active rentals):** Idempotent and safe. Default JVM connection and read behaviors are leveraged with central exception wrapping by `@RestControllerAdvice`.
* **Transactional / Financial Calls (Future/Payment operations):** Require strict idempotency keys, circuit breakers (e.g. Resilience4j), dedicated retry budgets, and distributed transaction patterns (Saga / Outbox).

---

##  API Endpoints

### 1. Get All Customers (Paginated)
Retrieves a paginated list of customers. Uses **1-based** page indexing.

* **URL**: `GET /api/customers`
* **Query Parameters**:
    * `page` (optional, default: `1`, minimum: `1`): Page number (1-based)
    * `size` (optional, default: `20`, min: `1`, max: `100`): Items per page
    * `sort` (optional, default: `customerId,asc`): Sorting criteria (`property,(asc|desc)`).  
      *Supported sort fields*: `customerId`, `firstName`, `lastName`, `email`, `storeId`, `createDate`.
* **Example Request**:
```bash
curl "http://localhost:8083/api/customers?page=1&size=2&sort=customerId,asc"
```
* **Sample Response (`200 OK`)**:
```json
{
  "data": [
    {
      "customerId": 1,
      "storeId": 1,
      "firstName": "MARY",
      "lastName": "SMITH",
      "email": "MARY.SMITH@sakilacustomer.org",
      "active": true,
      "createDate": "2006-02-14T22:04:36"
    },
    {
      "customerId": 2,
      "storeId": 1,
      "firstName": "PATRICIA",
      "lastName": "JOHNSON",
      "email": "PATRICIA.JOHNSON@sakilacustomer.org",
      "active": true,
      "createDate": "2006-02-14T22:04:36"
    }
  ],
  "pagination": {
    "page": 1,
    "size": 2,
    "total": 599,
    "totalPages": 300
  }
}
```

---

### 2. Get Customer by ID
Fetches complete customer details including address, city, and country.

* **URL**: `GET /api/customers/{id}`
* **Example Request**:
```bash
curl http://localhost:8083/api/customers/1
```
* **Sample Response (`200 OK`)**:
```json
{
  "customerId": 1,
  "storeId": 1,
  "firstName": "MARY",
  "lastName": "SMITH",
  "email": "MARY.SMITH@sakilacustomer.org",
  "active": true,
  "createDate": "2006-02-14T22:04:36",
  "address": {
    "addressId": 5,
    "address": "1913 Hanoi Way",
    "address2": null,
    "district": "Nagasaki",
    "city": "Sasebo",
    "country": "Japan",
    "postalCode": "35200",
    "phone": "28303384290"
  }
}
```

---

### 3. Register New Customer
Registers a new customer along with their address details.

* **URL**: `POST /api/customers`
* **Headers**: `Content-Type: application/json`
* **Example Request**:
```bash
curl -X POST http://localhost:8083/api/customers \
  -H "Content-Type: application/json" \
  -d '{
    "storeId": 1,
    "firstName": "JOHN",
    "lastName": "DOE",
    "email": "john.doe@example.com",
    "address": {
      "address": "123 Main Street",
      "address2": "Apt 4B",
      "district": "California",
      "cityId": 300,
      "postalCode": "90210",
      "phone": "5551234567"
    }
  }'
```
* **Sample Response (`201 Created`)**:
```json
{
  "customerId": 600,
  "storeId": 1,
  "firstName": "JOHN",
  "lastName": "DOE",
  "email": "john.doe@example.com",
  "active": true,
  "createDate": "2026-09-07T10:00:00",
  "address": {
    "addressId": 606,
    "address": "123 Main Street",
    "address2": "Apt 4B",
    "district": "California",
    "city": "Lethbridge",
    "country": "Canada",
    "postalCode": "90210",
    "phone": "5551234567"
  }
}
```

---

### 4. Get Active Customer Rentals
Retrieves all currently active (unreturned) rentals for a specific customer by querying `rental-service`.

* **URL**: `GET /api/customers/{id}/active-rentals`
* **Example Request**:
```bash
curl http://localhost:8083/api/customers/1/active-rentals
```
* **Sample Response (`200 OK`)**:
```json
[
  {
    "rentalId": 16051,
    "rentalDate": "2026-09-01T14:30:00",
    "inventoryId": 120,
    "filmId": 25,
    "filmTitle": "ACADEMY DINOSAUR",
    "returnDate": null
  }
]
```

---

##  Swagger / OpenAPI Documentation

Once the service is running, explore and test the endpoints via Swagger UI:

* **Swagger UI**: [http://localhost:8083/swagger-ui.html](http://localhost:8083/swagger-ui.html)
* **OpenAPI Specs**: [http://localhost:8083/v3/api-docs](http://localhost:8083/v3/api-docs)

---

##  API Testing & Prerequisites

### Prerequisites for End-to-End Testing (Postman)
Because `customer-service` calls downstream services for active rentals, ensure the following microservices are running:

| Service | Port | Database | Role in Active Rentals Flow |
|---|---|---|---|
| **`customer-service`** | `8083` | `customer_db` | Primary entry point (validates customer profile) |
| **`rental-service`** | `8082` | `rental_db` | Fetches customer rental records & active status |
| **`film-service`** | `8081` | `film_db` | Enriches rental records with film titles (called by `rental-service`) |

---

## ️ How to Run & Build

```bash
# Generate JOOQ metamodel classes against customer_db
mvn jooq-codegen:generate

# Run tests
mvn test

# Start the service locally (Liquibase will auto-migrate schema on boot)
mvn spring-boot:run
```