package com.example.rentalservice.controller;

import com.example.rentalservice.dto.PagedResponse;
import com.example.rentalservice.dto.RentalRequestDto;
import com.example.rentalservice.dto.RentalResponseDto;
import com.example.rentalservice.event.RentalReturnEventDto;
import com.example.rentalservice.service.RentalService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/rentals")
@RequiredArgsConstructor
public class RentalController {

    private final RentalService rentalService;

    /**
     * POST /api/rentals - Create new rental
     */
    @PostMapping
    public ResponseEntity<RentalResponseDto> createRental(@Valid @RequestBody RentalRequestDto requestDto) {
        RentalResponseDto createdRental = rentalService.createRental(requestDto);
        return ResponseEntity.status(HttpStatus.CREATED).body(createdRental);
    }

    /**
     * PUT /api/rentals/{id}/return - Process return
     */
    @PutMapping("/{id}/return")
    public ResponseEntity<RentalReturnEventDto> processReturn(@PathVariable("id") Integer rentalId) {
        RentalReturnEventDto returnEvent = rentalService.processReturn(rentalId);
        return ResponseEntity.ok(returnEvent);
    }

    /**
     * GET /api/rentals/customer/{customerId} - Customer rental history with pagination
     */
    @GetMapping("/customer/{customerId}")
    public ResponseEntity<PagedResponse<RentalResponseDto>> getCustomerRentalHistory(
            @PathVariable("customerId") Long customerId,
            @ParameterObject Pageable pageable) {
        PagedResponse<RentalResponseDto> history = rentalService.getCustomerRentalHistory(customerId, pageable);
        return ResponseEntity.ok(history);
    }
}
