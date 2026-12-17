# Customer Service

A Spring Boot microservice responsible for managing customer profiles, customer registration, address details, and tracking active customer rentals using **JOOQ** and **Liquibase** over an isolated **customer_db** MariaDB database.

---

## 📌 Features

* **Database-per-Service Isolation**: Completely decoupled from other services with its own dedicated database (`customer_db`).
* **Automated Database Migrations**: Uses **Liquibase** for version-controlled schema evolution (`country`, `city`, `address`, `customer`).
* **Customer Catalog with 1-Based Pagination**: Fetch customer profiles with customizable page number, page size, and dynamic sorting.
* **Full Customer Profile & Address Lookup**: Comprehensive customer details joined with their address, city, and country.
* **Customer Registration**: Transactional creation of customer profiles and associated address entities.
* **Active Rentals Integration Endpoint**: Endpoint dedicated to active customer rentals (prepared for inter-service communication with `rental-service`).
* **Type-Safe SQL via JOOQ**: DSL queries with compile-time safety across `customer`, `address`, `city`, and `country`.
* **API Documentation**: Interactive Swagger/OpenAPI documentation.

---

## ⚙️ Configuration & Port

* **Default Port**: `8083`
* **Database**: MariaDB (`customer_db` schema)
* **Tables Owned**: `customer`, `address`, `city`, `country`
* **Database Migration**: Liquibase (`src/main/resources/db/changelog/db.changelog-master.yaml`)

### Database Configuration (`application.properties`)
```properties
spring.datasource.url=jdbc:mariadb://localhost:3306/customer_db
spring.datasource.username=spring_user
spring.datasource.password=your_password
spring.datasource.driver-class-name=org.mariadb.jdbc.Driver

# Liquibase Settings
spring.liquibase.change-log=classpath:db/changelog/db.changelog-master.yaml
spring.liquibase.enabled=true
```

### Pagination Defaults (`application.properties`)
* `app.pagination.min-page-size`: `1`
* `app.pagination.max-page-size`: `100`
* `app.pagination.default-page-size`: `20`
* `app.pagination.default-sort-property`: `customerId`
* `app.pagination.default-sort-direction`: `ASC`

---

## 🚀 API Endpoints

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
Retrieves all currently active (unreturned) rentals for a specific customer.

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

## 🔄 Architecture & Migration Status (TODO)

* **Inter-Service Communication (`rental-service`)**:
  * In the monolithic Sakila database, active rentals were obtained via cross-table SQL joins (`rental` ➔ `inventory` ➔ `film`).
  * In this decoupled microservices architecture, `customer_db` only owns `customer`, `address`, `city`, and `country`.
  * **TODO**: Once `rental-service` migration is completed, replace the temporary repository placeholder in `findActiveRentalsByCustomerId` with an HTTP client call (`RestClient` / `WebClient`) targeting `rental-service` (`GET /api/rentals?customerId={id}&active=true`).

---

## 📖 Swagger / OpenAPI Documentation

Once the service is running, explore and test the endpoints via Swagger UI:

* **Swagger UI**: [http://localhost:8083/swagger-ui.html](http://localhost:8083/swagger-ui.html)
* **OpenAPI Specs**: [http://localhost:8083/v3/api-docs](http://localhost:8083/v3/api-docs)

---

## 🧪 API Testing

You can test the endpoints using:
* **cURL**: Using the command-line examples listed above.
* **Swagger UI**: Interactive UI at [http://localhost:8083/swagger-ui.html](http://localhost:8083/swagger-ui.html).
* **Postman**: Send HTTP requests directly to `http://localhost:8083/api/...` (e.g., `GET http://localhost:8083/api/customers?page=1&size=10`).

---

## 🛠️ How to Run & Build

```bash
# Generate JOOQ metamodel classes against customer_db
mvn jooq-codegen:generate

# Run tests
mvn test

# Start the service locally (Liquibase will auto-migrate schema on boot)
mvn spring-boot:run
```