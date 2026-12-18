# Rental Service

A Spring Boot microservice responsible for handling rental transactions, processing film returns, managing customer rental history, and publishing event notifications to RabbitMQ using **JOOQ** and **Liquibase** over an isolated **rental_db** MariaDB database.

---

##  Features

* **Database-per-Service Isolation**: Completely decoupled from other services with its own dedicated database (`rental_db`).
* **Automated Database Migrations**: Uses **Liquibase** for version-controlled schema evolution and seed data (`inventory`, `rental`).
* **Inventory Availability Enforcement**: Prevents double-rentals by checking active rental return status before confirming new transactions.
* **Customer Rental History with 1-Based Pagination**: Fetch customer rental history with customizable page number, page size, and dynamic sorting.
* **Event-Driven Messaging (RabbitMQ)**: Publishes `rental.created` and `rental.returned` events to a dedicated topic exchange.
* **Type-Safe SQL via JOOQ**: DSL queries with compile-time safety across `rental` and `inventory`.
* **API Documentation**: Interactive Swagger/OpenAPI documentation.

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

## ⚙️ Configuration & Port

* **Default Port**: `8082`
* **Database**: MariaDB (`rental_db` schema)
* **Tables Owned**: `inventory`, `rental`
* **Database Migration**: Liquibase (`src/main/resources/db/changelog/db.changelog-master.yaml`)

### Database Configuration (`application.properties`)
```properties
spring.datasource.url=jdbc:mariadb://localhost:3306/rental_db
spring.datasource.username=spring_user
spring.datasource.password=your_password
spring.datasource.driver-class-name=org.mariadb.jdbc.Driver

# Liquibase Settings
spring.liquibase.change-log=classpath:db/changelog/db.changelog-master.yaml
spring.liquibase.enabled=true
```

### RabbitMQ Configuration (`application.properties`)
```properties
spring.rabbitmq.host=localhost
spring.rabbitmq.port=5672
spring.rabbitmq.username=guest
spring.rabbitmq.password=guest

app.rabbitmq.exchange=rental-events
app.rabbitmq.routing-key.rental-created=rental.created
app.rabbitmq.routing-key.rental-returned=rental.returned
```

### Pagination Defaults (`application.properties`)
* `app.pagination.min-page-size`: `1`
* `app.pagination.max-page-size`: `100`
* `app.pagination.default-page-size`: `20`
* `app.pagination.default-sort-property`: `rentalId`
* `app.pagination.default-sort-direction`: `ASC`

---

##  API Endpoints

### 1. Create a New Rental
Creates a new rental record for available inventory and publishes a `rental.created` event to RabbitMQ.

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
Fetches paginated rental records associated with a specific customer with sorting support. Uses **1-based** page indexing.

* **URL**: `GET /api/rentals/customer/{customerId}`
* **Query Parameters**:
    * `page` (optional, default: `1`, minimum: `1`): Page number (1-based).
    * `size` (optional, default: `20`, min: `1`, max: `100`): Items per page.
    * `sort` (optional, default: `rentalId,asc`): Sorting criteria (`property,(asc|desc)`).  
      *Supported sort fields*: `rentalId`, `rentalDate`, `returnDate`, `inventoryId`, `customerId`, `staffId`.

#### How 1-Indexed Pagination & Database Offsets Work:
1. **Client / Frontend Perspective (1-Indexed):** Clients (React, cURL, Postman) request pages starting from `page=1`. Requests with `page=0` or negative numbers are rejected.
2. **Spring MVC Resolution (`spring.data.web.pageable.one-indexed-parameters=true`):** Spring automatically translates incoming 1-based parameter `page=1` into internal 0-based `Pageable.getPageNumber() == 0`.
3. **Database Query (SQL Offset Calculation):** In `RentalService` and `RentalRepository`, the database offset is calculated as `offset = pageNumber * pageSize`:
   * **Page 1 (`page=1`):** `offset = 0 * 20 = 0` ➔ fetches records `1` to `20`.
   * **Page 2 (`page=2`):** `offset = 1 * 20 = 20` ➔ fetches records `21` to `40`.
4. **Response Metadata:** The API wraps results in `PagedResponse` and returns `pagination.page` as 1-indexed (e.g. `1`, `2`, `3`).
5. **Frontend (e.g., React / UI) Best Practices:** The UI simply sends human-readable page numbers (`1`, `2`, `3...`) to the API and renders `data` and `pagination` directly without needing manual offset conversions.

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
      "customerId": 1,
      "returnDate": "2026-08-31T16:35:00",
      "staffId": 1
    },
    {
      "rentalId": 15000,
      "rentalDate": "2026-08-15T10:15:00",
      "inventoryId": 45,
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

##  RabbitMQ Event Contracts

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

##  Swagger / OpenAPI Documentation

Once the service is running, explore and test the endpoints via Swagger UI:

* **Swagger UI**: [http://localhost:8082/swagger-ui.html](http://localhost:8082/swagger-ui.html)
* **OpenAPI Specs**: [http://localhost:8082/v3/api-docs](http://localhost:8082/v3/api-docs)

---

##  API Testing

You can test the endpoints using:
* **cURL**: Using the command-line examples listed above.
* **Swagger UI**: Interactive UI at [http://localhost:8082/swagger-ui.html](http://localhost:8082/swagger-ui.html).
* **Postman**: Send HTTP requests directly to `http://localhost:8082/api/...` (e.g., `GET http://localhost:8082/api/rentals/customer/1?page=1&size=10`).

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