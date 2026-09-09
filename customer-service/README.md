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

    ### 1. Get All Customers (Paginated)
    Retrieves a paginated list of customers with optional sorting.

    - **Method:** `GET`
    - **URL:** `/api/customers`
    - **Query Parameters:**
      - `page` *(optional, default: `1`)*: 1-based page number
      - `size` *(optional, default: `20`, min: `1`, max: `100`)*: Page size
      - `sort` *(optional, default: `customerId,asc`)*: Sort field and direction (e.g. `firstName,desc`, `email,asc`)
    - **Response Status:** `200 OK`

    #### Example Response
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
        "size": 20,
        "total": 599,
        "totalPages": 30
      }
    }
    ```

    ---

    ### 2. Get Customer Details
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

    ### 3. Register New Customer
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

    ### 4. Get Active Customer Rentals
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
## Error Handling

The service handles exceptions centrally via `@RestControllerAdvice` and returns standard JSON error responses.

### Error Response Schema
```json
{
  "timestamp": "2026-09-08T10:30:00",
  "status": 404,
  "error": "Not Found",
  "message": "Customer with ID 9999 was not found"
}
```


### Handled Status Codes

| HTTP Status | Error Type | Scenario / Cause |
|---|---|---|
| `400 BAD REQUEST` | `Validation Error` | Invalid request payload, missing mandatory fields, or type mismatch |
| `404 NOT FOUND` | `Resource Not Found` | Requested customer ID or referenced city ID does not exist |
| `500 INTERNAL SERVER ERROR` | `Server Error` | Unhandled runtime exception or database connectivity issue |

---

## Testing

The project includes unit and slice tests covering the service and controller layers using **JUnit 5**, **Mockito**, and **Spring MockMvc**.

### Run Tests
```bash
mvn test
```

### Manual & Integration Testing (Postman)
    Endpoints can be tested manually using **Postman** against the running service:
    - Base URL: `http://localhost:8083`
    - Verify pagination, sorting, customer creation, and active rental lookups.