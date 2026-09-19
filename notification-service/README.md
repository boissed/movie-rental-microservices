# Notification Service

Part of the **movie-rental-microservices** architecture.  
Responsible for consuming asynchronous rental events from RabbitMQ, formatting customer notification messages, simulating email delivery via structured logs, and keeping a queryable notification history.

---

## Tech Stack
- **Java 17**
- **Spring Boot 3.x (Spring MVC)**
- **RabbitMQ** (AMQP for asynchronous event-driven consumption)
- **In-Memory Store** (Thread-safe `ConcurrentLinkedDeque` repository, extensible to jOOQ/MariaDB)
- **SpringDoc OpenAPI / Swagger UI**
- **Lombok**
- **Jakarta Validation**

---

## Infrastructure & Prerequisites

### RabbitMQ (Docker)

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

- **Stop the container:** `docker stop rabbitmq`
- **Start existing container:** `docker start rabbitmq`
- **View logs:** `docker logs -f rabbitmq`


---

## Service Configuration

The service runs on port `8084`.

Key properties in `application.properties`:
```properties
server.port=8084
spring.application.name=notification-service

# RabbitMQ Configuration
spring.rabbitmq.host=localhost
spring.rabbitmq.port=5672
spring.rabbitmq.username=guest
spring.rabbitmq.password=guest

# RabbitMQ Exchange, Queues & Routing Keys
app.rabbitmq.exchange=rental-events
app.rabbitmq.queues.rental-created=notification.rental.created.queue
app.rabbitmq.queues.rental-returned=notification.rental.returned.queue
app.rabbitmq.routing-key.rental-created=rental.created
app.rabbitmq.routing-key.rental-returned=rental.returned

# Pagination Configuration (1-indexed pages)
app.pagination.min-page-size=1
app.pagination.max-page-size=100
app.pagination.default-page-size=20
app.pagination.default-sort-property=createdAt
app.pagination.default-sort-direction=DESC
```


---

## API Documentation (Swagger UI)

Interactive OpenAPI / Swagger documentation is available when the service is running:

- **Swagger UI:** [http://localhost:8084/swagger-ui.html](http://localhost:8084/swagger-ui.html)
- **OpenAPI JSON Docs:** [http://localhost:8084/v3/api-docs](http://localhost:8084/v3/api-docs)

---

## REST Endpoints

### 1. Get All Notifications (Paginated)
Fetches a paginated history of all dispatched notifications (ordered by creation date descending).

- **Method:** `GET`
- **URL:** `/api/notifications`
- **URL with params:** `/api/notifications?page=1&size=10`
- **Query Parameters:**
    - `page` *(optional, default: 1)*: 1-based page index.
    - `size` *(optional, default: 20)*: Number of items per page (min: 1, max: 100).
- **Response Status:** `200 OK`

#### Example Response

```json
{
  "id": "e4b5c6d7-8e9f-4a1b-9c2d-3e4f5a6b7c8d",
  "customerId": 1,
  "rentalId": 16051,
  "eventType": "RENTAL_CREATED",
  "recipient": "customer_1@sakilacustomer.org",
  "subject": "Rental Confirmation - Rental #16051",
  "message": "Dear Customer 1, your rental #16051 for item #1 was successfully registered on 2026-08-31T16:22:20.",
  "createdAt": "2026-08-31T16:22:21"
}
```
---

### 2. Get Notifications by Customer ID
Fetches all notifications sent to a specific customer.

- **Method:** `GET`
- **URL:** `/api/notifications/customer/{customerId}`
- **Example Request:** `GET /api/notifications/customer/1`
- **Response Status:** `200 OK`

#### Example Response
```
json 
[ { 
  "id": "e4b5c6d7-8e9f-4a1b-9c2d-3e4f5a6b7c8d", 
  "customerId": 1, 
  "rentalId": 16051, 
  "eventType": "RENTAL_CREATED", 
  "recipient": "customer_1@sakilacustomer.org", 
  "subject": "Rental Confirmation - Rental #16051", 
  "message": "Dear Customer 1, your rental #16051 for item #1 was successfully registered on 2026-08-31T16:22:20.", 
  "createdAt": "2026-08-31T16:22:21" } ]
```
---
### 3. Get Notification by ID
Fetches the details of a single notification by its UUID.

- **Method:** `GET`
- **URL:** `/api/notifications/{id}`
- **Example Request:** `GET /api/notifications/e4b5c6d7-8e9f-4a1b-9c2d-3e4f5a6b7c8d`
- **Response Status:** `200 OK`

#### Example Response
```json 
{ 
  "id": "e4b5c6d7-8e9f-4a1b-9c2d-3e4f5a6b7c8d", 
  "customerId": 1, 
  "rentalId": 16051, 
  "eventType": "RENTAL_CREATED", 
  "recipient": "customer_1@sakilacustomer.org", 
  "subject": "Rental Confirmation - Rental #16051", 
  "message": "Dear Customer 1, your rental #16051 for item #1 was successfully registered on 2026-08-31T16:22:20.", 
  "createdAt": "2026-08-31T16:22:21" }
```
---
## RabbitMQ Event Consumers

The service consumes events published to the **`rental-events`** topic exchange.

### 1. `rental.created` Consumer
- **Queue:** `notification.rental.created.queue`
- **Routing Key:** `rental.created`
- **Incoming Payload (`RentalEventDto`):**
```json
{ 
  "rentalId": 16051, 
  "customerId": 1, 
  "inventoryId": 1, 
  "staffId": 1, 
  "rentalDate": "2026-08-31T16:22:20"
}
```

- **Action:** Generates a rental confirmation message, logs simulated email dispatch to console, and stores a `RENTAL_CREATED` notification.

---

### 2. `rental.returned` Consumer
- **Queue:** `notification.rental.returned.queue`
- **Routing Key:** `rental.returned`
- **Incoming Payload (`RentalReturnEventDto`):**

```json 
{ 
  "rentalId": 16051, 
  "customerId": 1, 
  "inventoryId": 1, 
  "returnDate": "2026-08-31T16:35:00"
}
```

- **Action:** Generates a rental return confirmation message, logs simulated email dispatch to console, and stores a `RENTAL_RETURNED` notification.

## Error Handling

The service handles exceptions centrally via `@RestControllerAdvice` and returns standardized JSON error responses matching other microservices.

### Error Response Schema

```json 
{ 
  "timestamp": "2026-08-31T16:40:00", 
  "status": 404, 
  "error": "Not Found", 
  "message": "Notification with ID uuid-999 was not found"
} 
```


### Handled Status Codes

| HTTP Status | Error Type | Scenario / Cause |
|---|---|---|
| `400 BAD REQUEST` | `Validation Error` | Invalid request payload or parameter type mismatch |
| `404 NOT FOUND` | `Resource Not Found` | Requested notification ID does not exist |
| `500 INTERNAL SERVER ERROR` | `Server Error` | Unhandled runtime exception |

---

## Testing

The project includes unit and slice tests covering the service, consumer, and controller layers using **JUnit 5**, **Mockito**, and **Spring MockMvc**.

### Run Tests

```bash
mvn test
```

### Manual & Integration Testing (Postman)

> **Prerequisite:** Ensure **RabbitMQ**, **`rental-service`** (`:8082`), and **`notification-service`** (`:8084`) are running.

1. Send `POST http://localhost:8082/api/rentals` (or `PUT /api/rentals/{id}/return`) in `rental-service`.
2. Check `notification-service` console logs for simulated email dispatch output.
3. Send `GET http://localhost:8084/api/notifications` (with optional pagination `?page=1&size=5`).
4. Test customer-specific filtering via `GET http://localhost:8084/api/notifications/customer/{customerId}`.

---

## 🔮 Future Enhancements & Roadmap

* **Persistent Database Storage (MariaDB / jOOQ):**  
  Implement a `JooqNotificationRepository` backed by a dedicated `notification_log` table to persist dispatched notifications across service restarts.
* **Real Email / SMS Gateway Integration:**  
  Replace simulated console logging with real delivery providers (e.g., Spring Mail / SMTP, SendGrid, or AWS SES).
* **Dead Letter Queue (DLQ):**  
  Configure a Dead Letter Exchange and Queue to handle and inspect malformed or unprocessable messages without message loss.
* **Overdue Rental Cron Job:**  
  Introduce a scheduled task (`@Scheduled`) to detect overdue rentals and publish reminder notifications automatically.
```

