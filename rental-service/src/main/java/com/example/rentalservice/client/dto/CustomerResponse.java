package com.example.rentalservice.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CustomerResponse(
        Long customerId,
        Long storeId,
        String firstName,
        String lastName,
        String email,
        Boolean active
) {}