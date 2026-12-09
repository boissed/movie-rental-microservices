# Film Service

A Spring Boot microservice responsible for managing film catalog metadata, complex multi-table searches, and actor filmographies using **JOOQ** and **Liquibase** over an isolated **film_db** MariaDB database.

---

## 📌 Features

* **Database-per-Service Isolation**: Completely decoupled from other services with its own dedicated database (`film_db`).
* **Automated Database Migrations**: Uses **Liquibase** for version-controlled schema evolution (`actor`, `film`, `film_actor`).
* **Film Catalog with 1-Based Pagination**: Fetch films with customizable page number, page size, and dynamic sorting.
* **Actor & Film Details**: Single film details joined with associated actors, and actor details with full filmography.
* **Search by Title**: Case-insensitive substring search for films.
* **Type-Safe SQL via JOOQ**: DSL queries with compile-time safety and joins over `film`, `actor`, and `film_actor`.
* **API Documentation**: Interactive Swagger/OpenAPI documentation.

---

## ⚙️ Configuration & Port

* **Default Port**: `8081`
* **Database**: MariaDB (`film_db` schema)
* **Tables Owned**: `actor`, `film`, `film_actor`
* **Database Migration**: Liquibase (`src/main/resources/db/changelog/db.changelog-master.yaml`)

### Database Configuration (`application.properties`)
```properties
spring.datasource.url=jdbc:mariadb://localhost:3306/film_db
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

---

## 🚀 API Endpoints

### 1. Get All Films (Paginated)
Retrieves a paginated list of films. Uses **1-based** page indexing.

* **URL**: `GET /api/films`
* **Query Parameters**:
    * `page` (optional, default: `1`, minimum: `1`): Page number (1-based)
    * `size` (optional, default: `20`, min: `1`, max: `100`): Items per page
    * `sort` (optional, default: `filmId,asc`): Sorting criteria (`property,(asc|desc)`).  
      *Supported sort fields*: `filmId`, `title`, `releaseYear`, `length`, `rentalRate`, `rating`.
* **Example Request**:
```bash
curl "http://localhost:8081/api/films?page=1&size=2&sort=title,asc"
```
* **Sample Response (`200 OK`)**:
```json
{
  "data": [
    {
      "filmId": 1,
      "title": "ACADEMY DINOSAUR",
      "description": "An Epic Drama of a Feminist And a Mad Scientist...",
      "releaseYear": 2006,
      "length": 86,
      "rentalRate": 0.99,
      "rating": "PG"
    },
    {
      "filmId": 2,
      "title": "ACE GOLDFINGER",
      "description": "A Astounding Epistle of a Database Administrator...",
      "releaseYear": 2006,
      "length": 48,
      "rentalRate": 4.99,
      "rating": "G"
    }
  ],
  "pagination": {
    "page": 1,
    "size": 2,
    "total": 1000,
    "totalPages": 500
  }
}
```

---

### 2. Get Film by ID (with Actors)
Retrieves film details alongside the list of actors starring in it.

* **URL**: `GET /api/films/{id}`
* **Example Request**:
```bash
curl http://localhost:8081/api/films/1
```
* **Sample Response (`200 OK`)**:
```json
{
  "filmId": 1,
  "title": "ACADEMY DINOSAUR",
  "description": "An Epic Drama of a Feminist And a Mad Scientist...",
  "releaseYear": 2006,
  "length": 86,
  "rentalRate": 0.99,
  "rating": "PG",
  "actors": [
    {
      "actorId": 1,
      "firstName": "PENELOPE",
      "lastName": "GUINESS"
    },
    {
      "actorId": 10,
      "firstName": "CHRISTIAN",
      "lastName": "GABLE"
    }
  ]
}
```

---

### 3. Search Films by Title
Searches for films whose title contains the specified query string (case-insensitive).

* **URL**: `GET /api/films/search`
* **Query Parameters**:
    * `title` (required): Search keyword
* **Example Request**:
```bash
curl "http://localhost:8081/api/films/search?title=DINOSAUR"
```
* **Sample Response (`200 OK`)**:
```json
[
  {
    "filmId": 1,
    "title": "ACADEMY DINOSAUR",
    "description": "An Epic Drama of a Feminist And a Mad Scientist...",
    "releaseYear": 2006,
    "length": 86,
    "rentalRate": 0.99,
    "rating": "PG"
  }
]
```

---

### 4. Get Actor with Filmography
Retrieves actor details along with all films they have starred in.

* **URL**: `GET /api/actors/{id}/films`
* **Example Request**:
```bash
curl http://localhost:8081/api/actors/1/films
```
* **Sample Response (`200 OK`)**:
```json
{
  "actorId": 1,
  "firstName": "PENELOPE",
  "lastName": "GUINESS",
  "films": [
    {
      "filmId": 1,
      "title": "ACADEMY DINOSAUR",
      "description": "An Epic Drama of a Feminist And a Mad Scientist...",
      "releaseYear": 2006,
      "length": 86,
      "rentalRate": 0.99,
      "rating": "PG"
    }
  ]
}
```

---

## 📖 Swagger / OpenAPI Documentation

Once the service is running, explore and test the endpoints via Swagger UI:

* **Swagger UI**: [http://localhost:8081/swagger-ui.html](http://localhost:8081/swagger-ui.html)
* **OpenAPI Specs**: [http://localhost:8081/v3/api-docs](http://localhost:8081/v3/api-docs)

---

## 🧪 API Testing

You can test the endpoints using:
* **cURL**: Using the command-line examples listed above.
* **Swagger UI**: Interactive UI at [http://localhost:8081/swagger-ui.html](http://localhost:8081/swagger-ui.html).
* **Postman**: Send HTTP requests directly to `http://localhost:8081/api/...` (e.g., `GET http://localhost:8081/api/films?page=1&size=10`).

---

## 🛠️ How to Run & Build

```bash
# Generate JOOQ metamodel classes against film_db
mvn clean compile

# Run tests
mvn test

# Start the service locally (Liquibase will auto-migrate schema on boot)
mvn spring-boot:run
```