package com.example.customerservice.dto;

import lombok.Builder;
import java.time.LocalDateTime;

@Builder
public record ActiveRentalDto(
        Long rentalId,
        LocalDateTime rentalDate,
        Long inventoryId,
        Long filmId,
        String filmTitle,
        LocalDateTime returnDate
) {}