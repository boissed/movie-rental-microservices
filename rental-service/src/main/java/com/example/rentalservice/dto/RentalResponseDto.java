package com.example.rentalservice.dto;

import lombok.Builder;
import java.time.LocalDateTime;

@Builder
public record RentalResponseDto(
    Integer rentalId,
    LocalDateTime rentalDate,
    Long inventoryId,
    Long customerId,
    LocalDateTime returnDate,
    Long staffId
) {}
