# Rental Service

Part of the **movie-rental-microservices** architecture.  
Responsible for handling rental transactions, processing film returns, managing customer rental history, and publishing event notifications to RabbitMQ.

---

## Tech Stack
- **Java 17**
- **Spring Boot 3.x (Spring MVC)**
- **jOOQ** (Type-safe SQL queries against MariaDB Sakila database)
- **MariaDB** (`rental`, `inventory` tables)
- **RabbitMQ** (AMQP for asynchronous event-driven messaging)
- **SpringDoc OpenAPI / Swagger UI**
- **Lombok**
- **Jakarta Validation**

---

## Infrastructure & Prerequisites

### 1. MariaDB (Sakila Database)
- **Port:** `3306`
- **Database:** `sakila`

### 2. RabbitMQ (Docker)

> **Prerequisite:** Ensure **Docker Desktop** is installed and running before executing the commands below.

1. **Create and run the container (first time only):**
```bash
docker run -d --name rabbitmq -p 5672:5672 -p 15672:15672 rabbitmq:3-management
```
- **AMQP Port:** `5672`
- **Management UI:** [http://localhost:15672](http://localhost:15672)
- **Default Username:** `guest`
- **Default Password:** `guest`

#### Managing the Docker Container
```bash
# Stop container
docker stop rabbitmq

# Start existing container
docker start rabbitmq

# View logs
docker logs -f rabbitmq
```

---

## Service Configuration

The service runs on port `8082`.

Key properties in `application.properties`:

```properties
server.port=8082

# MariaDB / jOOQ Datasource
spring.datasource.url=jdbc:mariadb://localhost:3306/sakila
spring.datasource.username=root
spring.datasource.password=secret
spring.datasource.driver-class-name=org.mariadb.jdbc.Driver

# RabbitMQ Configuration
spring.rabbitmq.host=localhost
spring.rabbitmq.port=5672
spring.rabbitmq.username=guest
spring.rabbitmq.password=guest

app.rabbitmq.exchange=rental-events
app.rabbitmq.routing-key.rental-created=rental.created
app.rabbitmq.routing-key.rental-returned=rental.returned

# Pagination Configuration (1-indexed pages)
app.pagination.min-page-size=1
app.pagination.max-page-size=100
app.pagination.default-page-size=20
```
---

## API Documentation (Swagger UI)

Interactive OpenAPI / Swagger documentation is available when the service is running:

- **Swagger UI:** [http://localhost:8082/swagger-ui.html](http://localhost:8082/swagger-ui.html)
- **OpenAPI JSON Docs:** [http://localhost:8082/v3/api-docs](http://localhost:8082/v3/api-docs)

> **Tip for Sorting in Swagger UI:** When using the `sort` field on paginated endpoints, provide the property and direction combined in a single entry (e.g., `rentalDate,desc` or `rentalId,asc`).


## REST Endpoints

### 1. Create a New Rental
Creates a new rental record and publishes a `rental.created` event to RabbitMQ.

- **Method:** `POST`
- **URL:** `/api/rentals`
- **Headers:** `Content-Type: application/json`

Request Body:

```json
{
  "inventoryId": 1,
  "customerId": 1,
  "staffId": 1
}
```
Response Status: `201 Created`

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
Marks a rental as returned by setting the return date and publishes a `rental.returned` event to RabbitMQ.

- **Method:** `PUT`
- **URL:** `/api/rentals/{id}/return`

Response Status: `200 OK`
```json
{
  "rentalId": 16051,
  "customerId": 1,
  "inventoryId": 1,
  "returnDate": "2026-08-31T16:35:00"
}
```
---

### 3. Customer Rental History
Fetches paginated rental records associated with a specific customer with sorting support.

- **Method:** `GET`
- **URL:** `/api/rentals/customer/{customerId}`
- **URL with param:** `/api/rentals/customer/1?page=1&size=5&sort=rentalDate,desc`
- **Query Parameters:**
- `page` *(optional, default: 1)*: 1-based page index.
- `size` *(optional, default: 20)*: Number of items per page (min: 1, max: 100).
- `sort` *(optional, default: `rentalId,asc`)*: Sort criteria (e.g. `rentalId,asc`, `rentalDate,desc`).  
*Allowed properties:* `rentalId`, `rentalDate`, `returnDate`, `inventoryId`, `customerId`, `staffId`

Response Status: `200 OK`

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
      }
    ],
    "pagination": {
      "page": 1,
      "size": 20,
      "total": 1,
      "totalPages": 1
    }
  }
  ```
  ---
## RabbitMQ Event Contracts

Events are published to the `TopicExchange` **`rental-events`**.

### 1. `rental.created`
> Published immediately after a new rental transaction is created.

- **Exchange:** `rental-events`
- **Routing Key:** `rental.created`
- **Payload (`RentalEventDto`):**

```json
{
  "rentalId": 16051,
  "customerId": 1,
  "inventoryId": 1,
  "staffId": 1,
  "rentalDate": "2026-08-31T16:22:20"
}
```

---

### 2. `rental.returned`
> Published immediately after a rented film is marked as returned.

- **Exchange:** `rental-events`
- **Routing Key:** `rental.returned`
- **Payload (`RentalReturnEventDto`):**

```json
{
  "rentalId": 16051,
  "customerId": 1,
  "inventoryId": 1,
  "returnDate": "2026-08-31T16:35:00"
}
```
---

## Error Handling

The service handles exceptions centrally via `@RestControllerAdvice` and returns standard JSON error responses.

### Error Response Schema

```json
{
  "timestamp": "2026-08-31T16:40:00",
  "status": 404,
  "error": "Not Found",
  "message": "Rental with ID 99999 was not found",
  "path": "/api/rentals/99999/return"
}
```

### Handled Status Codes

| HTTP Status | Error Type | Scenario / Cause |
|---|---|---|
| `400 BAD REQUEST` | `Validation Error` | Invalid request payload or missing mandatory fields |
| `404 NOT FOUND` | `Resource Not Found` | Requested rental ID does not exist |
| `409 CONFLICT` | `Inventory Conflict` | Inventory item is currently rented out and unavailable |
| `500 INTERNAL SERVER ERROR` | `Server Error` | Unhandled runtime exception or database connectivity issue |

---

## Testing

The project includes unit and slice tests covering the service and controller layers using **JUnit 5**, **Mockito**, and **Spring MockMvc**.

### Run Tests
```bash
mvn test
```