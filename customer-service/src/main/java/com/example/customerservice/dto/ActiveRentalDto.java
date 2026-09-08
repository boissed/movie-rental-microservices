package com.example.customerservice.dto;

import lombok.Builder;
import java.time.LocalDateTime;

@Builder
public record ActiveRentalDto(
        Integer rentalId,
        LocalDateTime rentalDate,
        Integer inventoryId,
        Integer filmId,
        String filmTitle,
        LocalDateTime returnDate
) {}