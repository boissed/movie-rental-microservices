package com.example.rentalservice.service;

import com.example.rentalservice.dto.PagedResponse;
import com.example.rentalservice.event.RentalEventDto;
import com.example.rentalservice.dto.RentalRequestDto;
import com.example.rentalservice.dto.RentalDto;
import com.example.rentalservice.event.RentalReturnEventDto;
import com.example.rentalservice.exception.InventoryNotAvailableException;
import com.example.rentalservice.exception.RentalNotFoundException;
import com.example.rentalservice.jooq.tables.records.RentalRecord;
import com.example.rentalservice.event.RentalEventPublisher;
import com.example.rentalservice.repository.RentalRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jooq.types.UInteger;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RentalService {

    private final RentalRepository rentalRepository;
    private final RentalEventPublisher eventPublisher;


    @Transactional
    public RentalDto createRental(RentalRequestDto requestDto) {
        log.info("Processing rental creation for inventoryId: {}, customerId: {}",
                requestDto.inventoryId(), requestDto.customerId());

        UInteger inventoryId = UInteger.valueOf(requestDto.inventoryId());
        UInteger customerId = UInteger.valueOf(requestDto.customerId());
        UInteger staffId = UInteger.valueOf(requestDto.staffId());

        // 1. Check if inventory item is available
        if (!rentalRepository.isInventoryAvailable(inventoryId)) {
            throw new InventoryNotAvailableException("Inventory item with ID " + requestDto.inventoryId() + " is currently rented out.");
        }

        // 2. Insert rental record and map directly to DTO
        LocalDateTime rentalDate = LocalDateTime.now();
        RentalDto responseDto = rentalRepository.createRental(inventoryId, customerId, staffId, rentalDate);

        // 3. Publish rental created event
        RentalEventDto event = RentalEventDto.builder()
                .rentalId(responseDto.rentalId())
                .customerId(requestDto.customerId())
                .inventoryId(requestDto.inventoryId())
                .staffId(requestDto.staffId())
                .rentalDate(rentalDate)
                .build();
        eventPublisher.publishRentalCreated(event);

        return responseDto;
    }


    @Transactional
    public RentalReturnEventDto processReturn(Integer rentalId) {
        log.info("Processing return for rentalId: {}", rentalId);

        // 1. Verify rental exists
        RentalDto existing = rentalRepository.findById(rentalId)
                .orElseThrow(() -> new RentalNotFoundException("Rental not found with ID: " + rentalId));

        // 2. If already returned, return the event without publishing duplicate
        if (existing.returnDate() != null) {
            log.warn("Rental with ID {} was already returned on {}", rentalId, existing.returnDate());
            return RentalReturnEventDto.builder()
                    .rentalId(existing.rentalId())
                    .customerId(existing.customerId())
                    .inventoryId(existing.inventoryId())
                    .returnDate(existing.returnDate())
                    .build();
        }

        // 3. Update return_date and map directly into event DTO
        LocalDateTime returnDate = LocalDateTime.now();
        RentalReturnEventDto returnEvent = rentalRepository.updateReturnDate(rentalId, returnDate)
                .orElseThrow(() -> new RentalNotFoundException("Failed to update return for rental ID: " + rentalId));

        // 4. Publish return event
        eventPublisher.publishRentalReturned(returnEvent);
        return returnEvent;
    }

    @Transactional(readOnly = true)
    public PagedResponse<RentalDto> getCustomerRentalHistory(Long customerId, Pageable pageable) {
        if (customerId == null || customerId <= 0) {
            throw new IllegalArgumentException("Customer ID must be a positive number");
        }

        UInteger uCustomerId = UInteger.valueOf(customerId);

        int pageSize = pageable.getPageSize();
        int offset = pageable.getPageNumber() * pageSize;

        List<RentalDto> rentals = rentalRepository.getCustomerRentalHistory(
                uCustomerId,
                offset,
                pageSize,
                pageable.getSort()
        );
        long total = rentalRepository.countByCustomerId(uCustomerId);

        int totalPages = (int) Math.ceil((double) total / pageSize);

        return new PagedResponse<>(
                rentals,
                new PagedResponse.PaginationMetadata(
                        pageable.getPageNumber() + 1,
                        pageSize,
                        total,
                        totalPages
                )
        );
    }
}