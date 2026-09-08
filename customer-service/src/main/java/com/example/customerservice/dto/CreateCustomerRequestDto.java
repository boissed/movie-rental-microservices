package com.example.customerservice.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Builder;

@Builder
public record CreateCustomerRequestDto(
    @NotNull(message = "Store ID is required")
    Integer storeId,

    @NotBlank(message = "First name is required")
    @Size(max = 45, message = "First name must not exceed 45 characters")
    String firstName,

    @NotBlank(message = "Last name is required")
    @Size(max = 45, message = "Last name must not exceed 45 characters")
    String lastName,

    @Email(message = "Invalid email format")
    @Size(max = 50, message = "Email must not exceed 50 characters")
    String email,

    @Valid
    @NotNull(message = "Address details are required")
    CreateAddressRequestDto address
) {}
