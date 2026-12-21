package com.example.rentalservice.dto;

import lombok.Builder;
import java.time.LocalDateTime;

@Builder
public record RentalDto(
        Long rentalId,
        LocalDateTime rentalDate,
        Long inventoryId,
        Long filmId,
        String filmTitle,
        Long customerId,
        LocalDateTime returnDate,
        Long staffId
) {}