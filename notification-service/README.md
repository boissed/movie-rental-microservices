# Notification Service

A Spring Boot microservice responsible for consuming asynchronous, enriched rental domain events (`rental.created`, `rental.returned`) from RabbitMQ, formatting customer notification messages with film metadata, simulating email delivery via structured logging, and maintaining a queryable in-memory notification history with 1-based pagination.

---

##  Features

* **Event-Driven Architecture (RabbitMQ)**: Asynchronously consumes self-contained "fat events" (`rental.created` and `rental.returned`) emitted by `rental-service`.
* **Zero Downstream Runtime Coupling**: Receives complete context (`customerEmail`, `filmId`, `filmTitle`) directly in the event payload, eliminating runtime HTTP calls to `customer-service` or `film-service`.
* **In-Memory Notification Store**: Thread-safe `ConcurrentLinkedDeque` repository (`InMemoryNotificationRepository`) maintaining recent notification history with full film and customer context without external database dependencies.
* **Notification Formatting & Email Simulation**: Assembles structured email messages with resolved film titles and customer email recipients, dispatching simulated email logs to the console.
* **Paginated Notification History**: Provides 1-based indexed REST pagination and customer-specific notification queries.
* **Consistent 64-bit Identifiers**: Standardized on `Long` for all entity and relational identifiers (`rentalId`, `customerId`, `filmId`, `inventoryId`, `staffId`).
* **API Documentation**: Interactive Swagger/OpenAPI documentation.

---

## ⚙️ Configuration & Port

* **Default Port**: `8084`
* **Storage**: In-memory repository (No relational database required)

### Key Properties (`application.properties`)
```properties
server.port=8084
spring.application.name=notification-service

# RabbitMQ Connection Details
spring.rabbitmq.host=localhost
spring.rabbitmq.port=5672
spring.rabbitmq.username=guest
spring.rabbitmq.password=guest

# RabbitMQ Exchange & Queue Configuration
app.rabbitmq.exchange=rental-events
app.rabbitmq.queues.rental-created=notification.rental.created.queue
app.rabbitmq.queues.rental-returned=notification.rental.returned.queue
app.rabbitmq.routing-key.rental-created=rental.created
app.rabbitmq.routing-key.rental-returned=rental.returned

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

## ️ Event-Driven Architecture Flow

```
[ rental-service ] (Port 8082)
       │
       ├─ Emits enriched `rental.created`  ───┐
       │  { rentalId, customerEmail,          │
       │    filmTitle, inventoryId, ... }     │
       │                                      │
       └─ Emits enriched `rental.returned` ───┤
          { rentalId, customerEmail,          │
            filmTitle, inventoryId, ... }     │
                                              ▼
                      [ RabbitMQ: rental-events (Topic Exchange) ]
                                              │
                     ┌────────────────────────┴────────────────────────┐
                     ▼                                                 ▼
       [ notification.rental.created.queue ]             [ notification.rental.returned.queue ]
                     │                                                 │
                     └────────────────────────┬────────────────────────┘
                                              ▼
                               [ notification-service ] (Port 8084)
                                  1. `RentalEventConsumer` consumes enriched payload
                                  2. `NotificationService` formats email subject & body:
                                     - Uses resolved `customerEmail` (or null if absent)
                                     - Includes `filmTitle` in message text
                                  3. Logs simulated email dispatch to console
                                  4. Persists record in `InMemoryNotificationRepository`
```

---

## ️ Infrastructure & Prerequisites

### RabbitMQ (Docker)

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

### 1. Get All Notifications (Paginated)
Fetches a paginated history of all dispatched notifications, sorted by creation date descending. Uses **1-based** page indexing.

* **URL**: `GET /api/notifications`
* **Query Parameters**:
    * `page` (optional, default: `1`, minimum: `1`): Page number (1-based index).
    * `size` (optional, default: `20`, min: `1`, max: `100`): Items per page.
* **Example Request**:
```bash
curl "http://localhost:8084/api/notifications?page=1&size=10"
```
* **Sample Response (`200 OK`)**:
```json
{
  "data": [
    {
      "id": "e4b5c6d7-8e9f-4a1b-9c2d-3e4f5a6b7c8d",
      "customerId": 1,
      "rentalId": 16051,
      "inventoryId": 1,
      "filmId": 1,
      "filmTitle": "ACADEMY DINOSAUR",
      "eventType": "RENTAL_CREATED",
      "recipient": "customer1@example.com",
      "subject": "Rental Confirmation - Rental #16051",
      "message": "Dear Customer 1, your rental #16051 for 'ACADEMY DINOSAUR' (item #1) was successfully registered on 2026-08-31T16:22:20.",
      "createdAt": "2026-08-31T16:22:21"
    }
  ],
  "pagination": {
    "page": 1,
    "size": 10,
    "total": 1,
    "totalPages": 1
  }
}
```

---

### 2. Get Notifications by Customer ID
Fetches all notifications dispatched to a specific customer.

* **URL**: `GET /api/notifications/customer/{customerId}`
* **Example Request**:
```bash
curl "http://localhost:8084/api/notifications/customer/1"
```
* **Sample Response (`200 OK`)**:
```json
[
  {
    "id": "e4b5c6d7-8e9f-4a1b-9c2d-3e4f5a6b7c8d",
    "customerId": 1,
    "rentalId": 16051,
    "inventoryId": 1,
    "filmId": 1,
    "filmTitle": "ACADEMY DINOSAUR",
    "eventType": "RENTAL_CREATED",
    "recipient": "customer1@example.com",
    "subject": "Rental Confirmation - Rental #16051",
    "message": "Dear Customer 1, your rental #16051 for 'ACADEMY DINOSAUR' (item #1) was successfully registered on 2026-08-31T16:22:20.",
    "createdAt": "2026-08-31T16:22:21"
  }
]
```

---

### 3. Get Notification by ID
Fetches a single notification record by its UUID identifier.

* **URL**: `GET /api/notifications/{id}`
* **Example Request**:
```bash
curl "http://localhost:8084/api/notifications/e4b5c6d7-8e9f-4a1b-9c2d-3e4f5a6b7c8d"
```
* **Sample Response (`200 OK`)**:
```json
{
  "id": "e4b5c6d7-8e9f-4a1b-9c2d-3e4f5a6b7c8d",
  "customerId": 1,
  "rentalId": 16051,
  "inventoryId": 1,
  "filmId": 1,
  "filmTitle": "ACADEMY DINOSAUR",
  "eventType": "RENTAL_CREATED",
  "recipient": "customer1@example.com",
  "subject": "Rental Confirmation - Rental #16051",
  "message": "Dear Customer 1, your rental #16051 for 'ACADEMY DINOSAUR' (item #1) was successfully registered on 2026-08-31T16:22:20.",
  "createdAt": "2026-08-31T16:22:21"
}
```

---

##  RabbitMQ Event Consumers ("Fat Events")

The service consumes events published to the **`rental-events`** topic exchange.

### 1. `rental.created` Consumer
* **Queue**: `notification.rental.created.queue`
* **Routing Key**: `rental.created`
* **Payload (`RentalEventDto`)**:
```json
{
  "rentalId": 16051,
  "customerId": 1,
  "customerEmail": "customer1@example.com",
  "inventoryId": 1,
  "filmId": 1,
  "filmTitle": "ACADEMY DINOSAUR",
  "staffId": 1,
  "rentalDate": "2026-08-31T16:22:20"
}
```
* **Action**: Generates a rental confirmation message mentioning the film title, logs simulated email dispatch to console, and stores a `RENTAL_CREATED` notification record.

---

### 2. `rental.returned` Consumer
* **Queue**: `notification.rental.returned.queue`
* **Routing Key**: `rental.returned`
* **Payload (`RentalReturnEventDto`)**:
```json
{
  "rentalId": 16051,
  "customerId": 1,
  "customerEmail": "customer1@example.com",
  "inventoryId": 1,
  "filmId": 1,
  "filmTitle": "ACADEMY DINOSAUR",
  "returnDate": "2026-08-31T16:35:00"
}
```
* **Action**: Generates a rental return confirmation message mentioning the film title, logs simulated email dispatch to console, and stores a `RENTAL_RETURNED` notification record.

---

##  Swagger / OpenAPI Documentation

Once the service is running, explore and test the endpoints via Swagger UI:

* **Swagger UI**: [http://localhost:8084/swagger-ui.html](http://localhost:8084/swagger-ui.html)
* **OpenAPI Specs**: [http://localhost:8084/v3/api-docs](http://localhost:8084/v3/api-docs)

---

##  API Testing & Prerequisites

### Prerequisites for End-to-End Testing (Postman)
Because `notification-service` is an asynchronous consumer, ensure the following components are running:

| Component | Port | Role in Notification Flow |
|---|---|---|
| **RabbitMQ** | `5672` / `15672` | Message broker routing rental events |
| **`rental-service`** | `8082` | Publishes enriched `rental.created` and `rental.returned` events |
| **`notification-service`** | `8084` | Consumes events, prints simulated email logs, serves history |

### Verification Steps
1. Start RabbitMQ and run `rental-service` (`:8082`) and `notification-service` (`:8084`).
2. Trigger a rental in `rental-service` via `POST http://localhost:8082/api/rentals`.
3. Check `notification-service` terminal logs for the `[SIMULATED EMAIL DISPATCH]` block showing the real recipient email and film title.
4. Verify the stored notification via `GET http://localhost:8084/api/notifications`.

---

## ️ How to Run & Build

```bash
# 1. Start RabbitMQ (Docker Desktop must be running)
docker start rabbitmq

# 2. Run unit and slice tests
mvn test

# 3. Start the service locally
mvn spring-boot:run
```

---

##  Future Enhancements & Roadmap

* **Persistent Database Storage (MariaDB / jOOQ)**: Implement a `JooqNotificationRepository` backed by a dedicated schema/table to persist dispatched notifications across restarts.
* **Real Email / SMS Gateway Integration**: Replace console logging with actual delivery integrations (e.g., Spring Mail / SMTP, SendGrid, AWS SES).
* **Dead Letter Queue (DLQ)**: Configure a Dead Letter Exchange and Queue to inspect and retry malformed or unprocessable messages.
* **Overdue Rental Cron Job**: Introduce a scheduled task (`@Scheduled`) to detect overdue rentals and send automated reminders.
```