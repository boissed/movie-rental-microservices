package com.example.rentalservice.service;

import com.example.rentalservice.dto.RentalRequestDto;
import com.example.rentalservice.dto.RentalResponseDto;
import com.example.rentalservice.event.RentalReturnEventDto;

import java.util.List;

public interface RentalService {
    RentalResponseDto createRental(RentalRequestDto requestDto);
    RentalReturnEventDto processReturn(Integer rentalId);
    List<RentalResponseDto> getCustomerRentalHistory(Long customerId);
}