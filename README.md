# Movie Rental Microservices

A distributed, event-driven movie rental backend built with **Spring Boot 3**, **JOOQ**, **MariaDB (Sakila Database)**, **RabbitMQ**, and **Spring Cloud Gateway**.

---

## 📌 Project Overview

This project simulates an enterprise movie rental system partitioned into autonomous microservices. It demonstrates core distributed systems concepts, including type-safe database interactions, asynchronous messaging for business events, and centralized API routing.

### Key Features

* **Type-Safe SQL with JOOQ**: Complex queries, pagination, and multi-table joins over the standard Sakila schema.
* **Event-Driven Messaging**: Asynchronous event publishing via **RabbitMQ** (e.g., rental creation, returns, overdue notices).
* **API Gateway Routing**: Central entry point with route predicates and filters via **Spring Cloud Gateway**.
* **Stateless Communication**: Clean RESTful APIs designed for lightweight inter-service and client interaction.
* **Modular Multi-Module Setup**: Clear separation of concerns with individual deployable Maven modules.

---

## 🏗️ Architecture & Modules

| Module | Port | Technology Highlights | Key Responsibilities |
| :--- | :--- | :--- | :--- |
| [**`film-service`**](./film-service/README.md) | `8081` | Spring Web, JOOQ, MariaDB | Catalog management, actor associations, category filtering, search |
| [**`rental-service`**](./rental-service/README.md) | `8082` | Spring Web, JOOQ, RabbitMQ Publisher | Rental transactions, inventory availability, event publishing |
| [**`customer-service`**](./customer-service/README.md) | `8083` | Spring Web, JOOQ, MariaDB | Customer management, rental history, address mapping |
| [**`notification-service`**](./notification-service/README.md) | `8084` | Spring Web, RabbitMQ Consumer | Listens to rental events, simulates customer notifications, logging |
| [**`api-gateway`**](./api-gateway/README.md) | `8080` | Spring Cloud Gateway | Central entry point, route forwarding, rate limiting, request logging |

---

## 🔄 Event Flow

```text
[ Client ] 
    │
    ▼
[ API Gateway :8080 ]
    │
    ├── /api/films/**        ──► [ Film Service :8081 ]
    ├── /api/customers/**    ──► [ Customer Service :8083 ]
    └── /api/rentals/**      ──► [ Rental Service :8082 ]
                                         │
                                   (Publishes Event)
                                         ▼
                                   [ RabbitMQ ]
                                         │
                                  (Consumes Event)
                                         ▼
                             [ Notification Service :8084 ]
```

## 🚀 Getting Started

### 1. Prerequisites

* **JDK 17+**
* **Maven 3.8+**
* **MariaDB** running locally with the `sakila` database loaded
* **RabbitMQ** running locally (or via Docker)


## 🛠️ Tech Stack

* **Java**: 17
* **Framework**: Spring Boot 3.x
* **Database Access**: JOOQ (Java Object Oriented Querying)
* **Database**: MariaDB (Sakila sample schema)
* **Message Broker**: RabbitMQ
* **API Gateway**: Spring Cloud Gateway
* **Build Tool**: Maven (Multi-Module)
* **Utilities**: Lombok, Jakarta EE

### 2. Infrastructure Setup (Docker Example)

```bash
# Start MariaDB & RabbitMQ
docker run -d --name mariadb-sakila -p 3306:3306 -e MYSQL_ROOT_PASSWORD=root mariadb:latest
docker run -d --name rabbitmq -p 5672:5672 -p 15672:15672 rabbitmq:3-management
```

### 3. Build & Run

```bash
# Build all modules from root
mvn clean install

# Run services individually (e.g., film-service)
cd film-service
mvn spring-boot:run
```

## 📋 Development Status

- [x] **film-service** (Catalog, search, actor queries)
- [ ] **rental-service** (In Progress)
- [ ] **customer-service** (Pending)
- [ ] **notification-service** (Pending)
- [ ] **api-gateway** (Pending)