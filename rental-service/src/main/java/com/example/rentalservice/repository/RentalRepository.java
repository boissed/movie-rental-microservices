package com.example.rentalservice.repository;

import com.example.rentalservice.jooq.tables.records.RentalRecord;
import org.jooq.DSLContext;
import org.jooq.types.UInteger;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static com.example.rentalservice.jooq.tables.Rental.RENTAL;

@Repository
public class RentalRepository {

    private final DSLContext dsl;

    public RentalRepository(DSLContext dsl) {
        this.dsl = dsl;
    }

    /**
     * Inserts a new rental record and returns the created record with generated ID and rental_date.
     */
    public RentalRecord createRental(UInteger inventoryId, UInteger customerId, UInteger staffId, LocalDateTime rentalDate) {
        return dsl.insertInto(RENTAL)
                .set(RENTAL.INVENTORY_ID, inventoryId)
                .set(RENTAL.CUSTOMER_ID, customerId)
                .set(RENTAL.STAFF_ID, staffId)
                .set(RENTAL.RENTAL_DATE, rentalDate)
                .returning()
                .fetchOne();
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
     * Finds a rental by its primary key ID.
     */
    public Optional<RentalRecord> findById(Integer rentalId) {
        return Optional.ofNullable(
                dsl.selectFrom(RENTAL)
                        .where(RENTAL.RENTAL_ID.eq(rentalId))
                        .fetchOne()
        );
    }

    /**
     * Updates return_date for a rental record and returns updated record.
     */
    public Optional<RentalRecord> updateReturnDate(Integer rentalId, LocalDateTime returnDate) {
        return Optional.ofNullable(
                dsl.update(RENTAL)
                        .set(RENTAL.RETURN_DATE, returnDate)
                        .set(RENTAL.LAST_UPDATE, LocalDateTime.now())
                        .where(RENTAL.RENTAL_ID.eq(rentalId))
                        .returning()
                        .fetchOne()
        );
    }

    /**
     * Finds all rentals for a specific customer, ordered by rental_date descending.
     */
    public List<RentalRecord> findByCustomerId(UInteger customerId) {
        return dsl.selectFrom(RENTAL)
                .where(RENTAL.CUSTOMER_ID.eq(customerId))
                .orderBy(RENTAL.RENTAL_DATE.desc())
                .fetch();
    }
}
