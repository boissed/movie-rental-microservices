--liquibase formatted sql

--changeset developer:001-create-inventory-table
CREATE TABLE inventory
(
    inventory_id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    film_id      INT UNSIGNED NOT NULL,
    store_id     INT UNSIGNED NOT NULL,
    last_update  TIMESTAMP DEFAULT CURRENT_TIMESTAMP() NOT NULL ON UPDATE CURRENT_TIMESTAMP()
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_fk_film_id ON inventory (film_id);
CREATE INDEX idx_store_id_film_id ON inventory (store_id, film_id);

--changeset developer:002-create-rental-table
CREATE TABLE rental
(
    rental_id    INT AUTO_INCREMENT PRIMARY KEY,
    rental_date  DATETIME NOT NULL,
    inventory_id INT UNSIGNED NOT NULL,
    customer_id  INT UNSIGNED NOT NULL,
    return_date  DATETIME NULL,
    staff_id     INT UNSIGNED NOT NULL,
    last_update  TIMESTAMP DEFAULT CURRENT_TIMESTAMP() NOT NULL ON UPDATE CURRENT_TIMESTAMP(),
    CONSTRAINT rental_date UNIQUE (rental_date, inventory_id, customer_id),
    CONSTRAINT fk_rental_inventory
        FOREIGN KEY (inventory_id) REFERENCES inventory (inventory_id)
            ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_fk_customer_id ON rental (customer_id);
CREATE INDEX idx_fk_inventory_id ON rental (inventory_id);
CREATE INDEX idx_fk_staff_id ON rental (staff_id);