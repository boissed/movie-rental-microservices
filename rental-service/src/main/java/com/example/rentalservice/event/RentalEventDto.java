package com.example.rentalservice.event;

import lombok.Builder;
import java.time.LocalDateTime;

@Builder
public record RentalEventDto(
        Long rentalId,
        Long customerId,
        String customerEmail,
        Long inventoryId,
        Long filmId,
        String filmTitle,
        Long staffId,
        LocalDateTime rentalDate
) {}