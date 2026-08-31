package com.example.rentalservice.event;

import lombok.Builder;
import java.io.Serializable;
import java.time.LocalDateTime;

@Builder
public record RentalReturnEventDto(
    Integer rentalId,
    Long customerId,
    Long inventoryId,
    LocalDateTime returnDate
) implements Serializable {}
