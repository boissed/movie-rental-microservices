package com.example.customerservice.client.dto;

import lombok.Builder;
import java.time.LocalDateTime;

@Builder
public record RentalItemResponse(
        Long rentalId,
        LocalDateTime rentalDate,
        Long inventoryId,
        Long customerId,
        LocalDateTime returnDate,
        Long staffId,
        Long filmId,
        String filmTitle
) {}