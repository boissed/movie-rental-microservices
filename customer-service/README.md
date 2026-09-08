# Customer Service

Part of the **movie-rental-microservices** architecture.  
Responsible for managing customer profiles, customer registration, and tracking active rentals.

---

## Tech Stack
- **Java 17**
- **Spring Boot 3.x (Spring MVC)**
- **jOOQ** (Type-safe SQL queries against MariaDB Sakila database)
- **MariaDB** (`customer`, `address`, `city`, `country`, `rental` tables)
- **SpringDoc OpenAPI / Swagger UI**
- **Lombok**
- **Jakarta Validation**

---

## Infrastructure & Prerequisites

### MariaDB (Sakila Database)
- **Port:** `3306`
- **Database:** `sakila`

---

## Service Configuration

The service runs on port `8083`.

Key properties in `application.properties`:

```properties
server.port=8083

# MariaDB / jOOQ Datasource
spring.datasource.url=jdbc:mariadb://localhost:3306/sakila
spring.datasource.username=root
spring.datasource.password=secret
spring.datasource.driver-class-name=org.mariadb.jdbc.Driver
```

## API Documentation (Swagger UI)

Interactive OpenAPI / Swagger documentation is available when the service is running:

- **Swagger UI:** [http://localhost:8083/swagger-ui.html](http://localhost:8083/swagger-ui.html)
- **OpenAPI JSON Docs:** [http://localhost:8083/v3/api-docs](http://localhost:8083/v3/api-docs)

## REST Endpoints

### 1. Get Customer Details
Fetches full customer details including address, city, and country.

- **Method:** `GET`
- **URL:** `/api/customers/{id}`
- **Response Status:** `200 OK`

#### Example Response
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

### 2. Register New Customer
Registers a new customer along with their address details.

- **Method:** `POST`
- **URL:** `/api/customers`
- **Headers:** `Content-Type: application/json`
- **Response Status:** `201 Created`

#### Request Body
```json
{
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
}
```

#### Example Response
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
    "city": "Los Angeles",
    "country": "United States",
    "postalCode": "90210",
    "phone": "5551234567"
  }
}
```

---

### 3. Get Active Customer Rentals
Retrieves all currently active (unreturned) rentals for a specific customer.

- **Method:** `GET`
- **URL:** `/api/customers/{id}/active-rentals`
- **Response Status:** `200 OK`

#### Example Response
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