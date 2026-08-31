package com.example.rentalservice.event;

import lombok.Builder;
import java.io.Serializable;
import java.time.LocalDateTime;

@Builder
public record RentalEventDto(
    Integer rentalId,
    Long customerId,
    Long inventoryId,
    LocalDateTime rentalDate
) implements Serializable {}
