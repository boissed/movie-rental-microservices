package com.example.rentalservice.event;

import lombok.Builder;
import java.time.LocalDateTime;

@Builder
public record RentalEventDto(
        Long rentalId,
        Long customerId,
        Long inventoryId,
        Long staffId,
        LocalDateTime rentalDate
) {}