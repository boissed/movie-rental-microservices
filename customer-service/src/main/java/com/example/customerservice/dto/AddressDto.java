package com.example.customerservice.dto;

import lombok.Builder;

@Builder
public record AddressDto(
        Integer addressId,
        String address,
        String address2,
        String district,
        String city,
        String country,
        String postalCode,
        String phone
) {}