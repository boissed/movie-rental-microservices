
package com.example.rentalservice.event;

import lombok.Builder;
import java.time.LocalDateTime;

@Builder
public record RentalReturnEventDto(
        Long rentalId,
        Long customerId,
        Long inventoryId,
        LocalDateTime returnDate
) {}