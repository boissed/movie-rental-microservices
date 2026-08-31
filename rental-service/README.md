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
- **Lombok**
- **Jakarta Validation**

---

## Infrastructure & Prerequisites

### 1. MariaDB (Sakila Database)
- **Port:** `3306`
- **Database:** `sakila`

### 2. RabbitMQ (Docker)
Start the RabbitMQ container with the management plugin enabled:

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
```

---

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
Fetches all rental records associated with a specific customer, ordered by rental date descending.

- **Method:** `GET`
- **URL:** `/api/rentals/customer/{customerId}`

Response Status: `200 OK`

```json
[
  {
    "rentalId": 16051,
    "rentalDate": "2026-08-31T16:22:20",
    "inventoryId": 1,
    "customerId": 1,
    "returnDate": "2026-08-31T16:35:00",
    "staffId": 1
  }
]


---

## RabbitMQ Event Contracts

| Event Payload | Routing Key | Exchange | Trigger Description |
|---|---|---|---|
| `RentalEventDto` | `rental.created` | `rental-events` | Published immediately after a new rental is saved. |
| `RentalReturnEventDto` | `rental.returned` | `rental-events` | Published immediately after an item return is processed. |

---

## Error Handling

The service uses a global exception handler (`@RestControllerAdvice`) to return standard HTTP status responses:

| Status Code | Reason | Cause |
|---|---|---|
| `400 Bad Request` | Validation Error | Missing or invalid request fields |
| `404 Not Found` | Not Found | Rental record does not exist |
| `409 Conflict` | Inventory Conflict | Inventory item is currently rented out |
| `500 Internal Server Error` | Server Error | Unhandled runtime or connection error |