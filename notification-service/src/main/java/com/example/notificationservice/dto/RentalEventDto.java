package com.example.notificationservice.dto;

import lombok.Builder;
import java.time.LocalDateTime;

@Builder
public record RentalEventDto(
        Integer rentalId,
        Long customerId,
        Long inventoryId,
        Long staffId,
        LocalDateTime rentalDate
) {}
