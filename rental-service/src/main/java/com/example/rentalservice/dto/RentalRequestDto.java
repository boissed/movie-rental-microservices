package com.example.rentalservice.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Builder;

@Builder
public record RentalRequestDto(
    @NotNull(message = "Inventory ID is required")
    @Positive(message = "Inventory ID must be positive")
    Long inventoryId,

    @NotNull(message = "Customer ID is required")
    @Positive(message = "Customer ID must be positive")
    Long customerId,

    @NotNull(message = "Staff ID is required")
    @Positive(message = "Staff ID must be positive")
    Long staffId
) {}
