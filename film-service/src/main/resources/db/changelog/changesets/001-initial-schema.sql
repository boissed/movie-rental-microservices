--liquibase formatted sql

--changeset author:film-service:001-create-actor-table
CREATE TABLE IF NOT EXISTS `actor` (
    `actor_id` INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    `first_name` VARCHAR(45) NOT NULL,
    `last_name` VARCHAR(45) NOT NULL,
    `last_update` TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP NOT NULL,
    INDEX `idx_actor_last_name` (`last_name`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

--changeset author:film-service:002-create-film-table
CREATE TABLE IF NOT EXISTS `film` (
    `film_id` INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    `title` VARCHAR(255) NOT NULL,
    `description` TEXT NULL,
    `release_year` YEAR NULL,
    `language_id` INT UNSIGNED NOT NULL DEFAULT 1,
    `original_language_id` INT UNSIGNED NULL,
    `rental_duration` TINYINT UNSIGNED NOT NULL DEFAULT 3,
    `rental_rate` DECIMAL(4, 2) NOT NULL DEFAULT 4.99,
    `length` SMALLINT UNSIGNED NULL,
    `replacement_cost` DECIMAL(5, 2) NOT NULL DEFAULT 19.99,
    `rating` ENUM('G', 'PG', 'PG-13', 'R', 'NC-17') DEFAULT 'G' NULL,
    `special_features` SET('Trailers', 'Commentaries', 'Deleted Scenes', 'Behind the Scenes') NULL,
    `last_update` TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP NOT NULL,
    INDEX `idx_fk_language_id` (`language_id`),
    INDEX `idx_fk_original_language_id` (`original_language_id`),
    INDEX `idx_title` (`title`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

--changeset author:film-service:003-create-film-actor-table
CREATE TABLE IF NOT EXISTS `film_actor` (
    `actor_id` INT UNSIGNED NOT NULL,
    `film_id` INT UNSIGNED NOT NULL,
    `last_update` TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP NOT NULL,
    PRIMARY KEY (`actor_id`, `film_id`),
    INDEX `idx_fk_film_id` (`film_id`),
    CONSTRAINT `fk_film_actor_actor`
        FOREIGN KEY (`actor_id`) REFERENCES `actor` (`actor_id`)
            ON DELETE RESTRICT
            ON UPDATE CASCADE,
    CONSTRAINT `fk_film_actor_film`
        FOREIGN KEY (`film_id`) REFERENCES `film` (`film_id`)
            ON DELETE RESTRICT
            ON UPDATE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;