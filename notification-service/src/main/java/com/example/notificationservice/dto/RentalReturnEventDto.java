package com.example.notificationservice.dto;

import lombok.Builder;
import java.time.LocalDateTime;

@Builder
public record RentalReturnEventDto(
    Integer rentalId,
    Long customerId,
    Long inventoryId,
    LocalDateTime returnDate
) {}
