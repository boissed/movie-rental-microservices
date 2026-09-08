package com.example.customerservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Builder;

@Builder
public record CreateAddressRequestDto(
        @NotBlank(message = "Address line 1 is required")
        @Size(max = 50, message = "Address line 1 must not exceed 50 characters")
        String address,

        @Size(max = 50, message = "Address line 2 must not exceed 50 characters")
        String address2,

        @NotBlank(message = "District is required")
        @Size(max = 20, message = "District must not exceed 20 characters")
        String district,

        @NotNull(message = "City ID is required")
        Integer cityId,

        @Size(max = 10, message = "Postal code must not exceed 10 characters")
        String postalCode,

        @NotBlank(message = "Phone number is required")
        @Size(max = 20, message = "Phone number must not exceed 20 characters")
        String phone
) {}