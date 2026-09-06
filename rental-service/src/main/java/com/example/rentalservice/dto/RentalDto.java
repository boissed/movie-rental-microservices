package com.example.rentalservice.dto;

import lombok.Builder;
import java.time.LocalDateTime;

@Builder
public record RentalDto(
    Integer rentalId,
    LocalDateTime rentalDate,
    Long inventoryId,
    Long customerId,
    LocalDateTime returnDate,
    Long staffId
) {}
