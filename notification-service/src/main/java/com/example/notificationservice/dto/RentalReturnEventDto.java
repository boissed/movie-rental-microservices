package com.example.notificationservice.dto;

import lombok.Builder;
import java.time.LocalDateTime;

@Builder
public record RentalReturnEventDto(
        Long rentalId,
        Long customerId,
        String customerEmail,
        Long inventoryId,
        Long filmId,
        String filmTitle,
        LocalDateTime returnDate
) {}