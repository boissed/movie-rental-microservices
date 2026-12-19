package com.example.customerservice.client.dto;

import lombok.Builder;
import java.time.LocalDateTime;

@Builder
public record RentalItemResponse(
        Integer rentalId,
        LocalDateTime rentalDate,
        Integer inventoryId,
        Integer customerId,
        LocalDateTime returnDate,
        Integer staffId,
        Integer filmId,
        String filmTitle
) {}
