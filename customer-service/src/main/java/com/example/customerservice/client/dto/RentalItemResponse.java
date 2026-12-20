
package com.example.customerservice.client.dto;

import lombok.Builder;
import java.time.LocalDateTime;

@Builder
public record RentalItemResponse(
        Integer rentalId,
        LocalDateTime rentalDate,
        Long inventoryId,
        Long customerId,
        LocalDateTime returnDate,
        Long staffId
) {}