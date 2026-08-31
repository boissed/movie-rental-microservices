package com.example.rentalservice.mapper;

import com.example.rentalservice.dto.RentalResponseDto;
import com.example.rentalservice.jooq.tables.records.RentalRecord;
import org.springframework.stereotype.Component;

@Component
public class RentalMapper {

    public RentalResponseDto toDto(RentalRecord record) {
        if (record == null) {
            return null;
        }
        return RentalResponseDto.builder()
                .rentalId(record.getRentalId())
                .rentalDate(record.getRentalDate())
                .inventoryId(record.getInventoryId() != null ? record.getInventoryId().longValue() : null)
                .customerId(record.getCustomerId() != null ? record.getCustomerId().longValue() : null)
                .returnDate(record.getReturnDate())
                .staffId(record.getStaffId() != null ? record.getStaffId().longValue() : null)
                .build();
    }
}
