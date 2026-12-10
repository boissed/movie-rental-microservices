--liquibase formatted sql

--changeset author:customer-service id:001-create-country-table
CREATE TABLE country
(
    country_id  INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    country     VARCHAR(50) NOT NULL,
    last_update TIMESTAMP DEFAULT CURRENT_TIMESTAMP() NOT NULL ON UPDATE CURRENT_TIMESTAMP()
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--changeset author:customer-service id:002-create-city-table
CREATE TABLE city
(
    city_id     INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    city        VARCHAR(50) NOT NULL,
    country_id  INT UNSIGNED NOT NULL,
    last_update TIMESTAMP DEFAULT CURRENT_TIMESTAMP() NOT NULL ON UPDATE CURRENT_TIMESTAMP(),
    CONSTRAINT fk_city_country
        FOREIGN KEY (country_id) REFERENCES country (country_id)
            ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_fk_country_id ON city (country_id);

--changeset author:customer-service id:003-create-address-table
CREATE TABLE address
(
    address_id  INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    address     VARCHAR(50) NOT NULL,
    address2    VARCHAR(50) NULL,
    district    VARCHAR(20) NOT NULL,
    city_id     INT UNSIGNED NOT NULL,
    postal_code VARCHAR(10) NULL,
    phone       VARCHAR(20) NOT NULL,
    last_update TIMESTAMP DEFAULT CURRENT_TIMESTAMP() NOT NULL ON UPDATE CURRENT_TIMESTAMP(),
    CONSTRAINT fk_address_city
        FOREIGN KEY (city_id) REFERENCES city (city_id)
            ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_fk_city_id ON address (city_id);

--changeset author:customer-service id:004-create-customer-table
CREATE TABLE customer
(
    customer_id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    store_id    INT UNSIGNED NOT NULL,
    first_name  VARCHAR(45) NOT NULL,
    last_name   VARCHAR(45) NOT NULL,
    email       VARCHAR(50) NULL,
    address_id  INT UNSIGNED NOT NULL,
    active      TINYINT(1) DEFAULT 1 NOT NULL,
    create_date DATETIME NOT NULL,
    last_update TIMESTAMP DEFAULT CURRENT_TIMESTAMP() NOT NULL ON UPDATE CURRENT_TIMESTAMP(),
    CONSTRAINT fk_customer_address
        FOREIGN KEY (address_id) REFERENCES address (address_id)
            ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_fk_address_id ON customer (address_id);
CREATE INDEX idx_fk_store_id ON customer (store_id);
CREATE INDEX idx_last_name ON customer (last_name);