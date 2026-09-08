package com.example.customerservice.dto;

import lombok.Builder;
import java.time.LocalDateTime;

@Builder
public record CustomerResponseDto(
        Integer customerId,
        Integer storeId,
        String firstName,
        String lastName,
        String email,
        Boolean active,
        LocalDateTime createDate,
        AddressDto address
) {}