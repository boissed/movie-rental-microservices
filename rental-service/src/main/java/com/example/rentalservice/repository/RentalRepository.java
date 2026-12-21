package com.example.rentalservice.repository;

import com.example.rentalservice.dto.RentalDto;
import com.example.rentalservice.event.RentalReturnEventDto;
import org.jooq.DSLContext;
import org.jooq.SortField;
import org.jooq.types.UInteger;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static com.example.rentalservice.jooq.tables.Inventory.INVENTORY;
import static com.example.rentalservice.jooq.tables.Rental.RENTAL;

@Repository
public class RentalRepository {

    private final DSLContext dsl;

    public RentalRepository(DSLContext dsl) {
        this.dsl = dsl;
    }

    /**
     * Inserts a new rental record and returns the created record with generated ID, rental_date, and associated film_id.
     */
    public RentalDto createRental(UInteger inventoryId, UInteger customerId, UInteger staffId, LocalDateTime rentalDate) {
        Integer generatedRentalId = dsl.insertInto(RENTAL)
                .set(RENTAL.INVENTORY_ID, inventoryId)
                .set(RENTAL.CUSTOMER_ID, customerId)
                .set(RENTAL.STAFF_ID, staffId)
                .set(RENTAL.RENTAL_DATE, rentalDate)
                .returning(RENTAL.RENTAL_ID)
                .fetchOne()
                .getRentalId();

        return findById(generatedRentalId.longValue()).orElseThrow();
    }

    /**
     * Checks if an inventory item is currently rented out and not yet returned.
     * Returns true if available, false if currently rented.
     */
    public boolean isInventoryAvailable(UInteger inventoryId) {
        return !dsl.fetchExists(
                dsl.selectFrom(RENTAL)
                        .where(RENTAL.INVENTORY_ID.eq(inventoryId))
                        .and(RENTAL.RETURN_DATE.isNull())
        );
    }

    /**
     * Finds a rental by its primary key ID, joined with inventory to obtain filmId.
     */
    public Optional<RentalDto> findById(Long rentalId) {
        if (rentalId == null) {
            return Optional.empty();
        }

        return Optional.ofNullable(
                dsl.select(
                                RENTAL.RENTAL_ID,
                                RENTAL.RENTAL_DATE,
                                RENTAL.INVENTORY_ID,
                                INVENTORY.FILM_ID,
                                RENTAL.CUSTOMER_ID,
                                RENTAL.RETURN_DATE,
                                RENTAL.STAFF_ID
                        )
                        .from(RENTAL)
                        .join(INVENTORY).on(RENTAL.INVENTORY_ID.eq(INVENTORY.INVENTORY_ID))
                        .where(RENTAL.RENTAL_ID.eq(rentalId.intValue()))
                        .fetchOneInto(RentalDto.class)
        );
    }

    public Optional<RentalReturnEventDto> updateReturnDate(Long rentalId, LocalDateTime returnDate) {
        if (rentalId == null) {
            return Optional.empty();
        }

        return Optional.ofNullable(
                dsl.update(RENTAL)
                        .set(RENTAL.RETURN_DATE, returnDate)
                        .set(RENTAL.LAST_UPDATE, LocalDateTime.now())
                        .where(RENTAL.RENTAL_ID.eq(rentalId.intValue()))
                        .returning()
                        .fetchOneInto(RentalReturnEventDto.class)
        );
    }

    /**
     * Fetches paginated rental history DTOs for a specific customer with sorting, joined with inventory to obtain filmId.
     */
    public List<RentalDto> getCustomerRentalHistory(UInteger customerId, int offset, int limit, Sort sort) {
        return dsl.select(
                        RENTAL.RENTAL_ID,
                        RENTAL.RENTAL_DATE,
                        RENTAL.INVENTORY_ID,
                        INVENTORY.FILM_ID,
                        RENTAL.CUSTOMER_ID,
                        RENTAL.RETURN_DATE,
                        RENTAL.STAFF_ID
                )
                .from(RENTAL)
                .join(INVENTORY).on(RENTAL.INVENTORY_ID.eq(INVENTORY.INVENTORY_ID))
                .where(RENTAL.CUSTOMER_ID.eq(customerId))
                .orderBy(convertSortToJooq(sort))
                .limit(limit)
                .offset(offset)
                .fetchInto(RentalDto.class);
    }

    /**
     * Counts total rental records for a specific customer.
     */
    public long countByCustomerId(UInteger customerId) {
        return dsl.selectCount()
                .from(RENTAL)
                .where(RENTAL.CUSTOMER_ID.eq(customerId))
                .fetchSingle()
                .value1();
    }

    /**
     * Converts Spring Data Sort to jOOQ SortFields.
     */
    private List<SortField<?>> convertSortToJooq(Sort sort) {
        List<SortField<?>> sortFields = new ArrayList<>();

        if (sort.isUnsorted()) {
            sortFields.add(RENTAL.RENTAL_DATE.desc());
            sortFields.add(RENTAL.RENTAL_ID.desc());
            return sortFields;
        }

        for (Sort.Order order : sort) {
            var field = switch (order.getProperty().toLowerCase()) {
                case "rentalid", "rental_id" -> RENTAL.RENTAL_ID;
                case "rentaldate", "rental_date" -> RENTAL.RENTAL_DATE;
                case "returndate", "return_date" -> RENTAL.RETURN_DATE;
                case "inventoryid", "inventory_id" -> RENTAL.INVENTORY_ID;
                case "filmid", "film_id" -> INVENTORY.FILM_ID;
                case "customerid", "customer_id" -> RENTAL.CUSTOMER_ID;
                case "staffid", "staff_id" -> RENTAL.STAFF_ID;
                default -> throw new IllegalArgumentException(
                        "Invalid sort property: " + order.getProperty() +
                                ". Allowed: rentalId, rentalDate, returnDate, inventoryId, filmId, customerId, staffId"
                );
            };

            sortFields.add(order.isAscending() ? field.asc() : field.desc());
        }

        return sortFields;
    }
}