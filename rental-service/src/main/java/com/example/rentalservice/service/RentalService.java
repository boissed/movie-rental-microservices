package com.example.rentalservice.service;

import com.example.rentalservice.dto.PagedResponse;
import com.example.rentalservice.event.RentalEventDto;
import com.example.rentalservice.dto.RentalRequestDto;
import com.example.rentalservice.dto.RentalResponseDto;
import com.example.rentalservice.event.RentalReturnEventDto;
import com.example.rentalservice.exception.InventoryNotAvailableException;
import com.example.rentalservice.exception.RentalNotFoundException;
import com.example.rentalservice.jooq.tables.records.RentalRecord;
import com.example.rentalservice.mapper.RentalMapper;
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
    private final RentalMapper rentalMapper;
    private final RentalEventPublisher eventPublisher;

    @Transactional
    public RentalResponseDto createRental(RentalRequestDto requestDto) {
        log.info("Processing rental creation for inventoryId: {}, customerId: {}",
                requestDto.inventoryId(), requestDto.customerId());

        UInteger inventoryId = UInteger.valueOf(requestDto.inventoryId());
        UInteger customerId = UInteger.valueOf(requestDto.customerId());
        UInteger staffId = UInteger.valueOf(requestDto.staffId());

        // 1. Check if inventory item is available
        if (!rentalRepository.isInventoryAvailable(inventoryId)) {
            throw new InventoryNotAvailableException("Inventory item with ID " + requestDto.inventoryId() + " is currently rented out.");
        }

        // 2. Insert rental record
        LocalDateTime rentalDate = LocalDateTime.now();
        RentalRecord createdRecord = rentalRepository.createRental(inventoryId, customerId, staffId, rentalDate);

        // 3. Map to DTO
        RentalResponseDto responseDto = rentalMapper.toDto(createdRecord);

        // 4. Publish rental created event
        RentalEventDto event = RentalEventDto.builder()
                .rentalId(createdRecord.getRentalId())
                .customerId(requestDto.customerId())
                .inventoryId(requestDto.inventoryId())
                .rentalDate(rentalDate)
                .build();
        eventPublisher.publishRentalCreated(event);

        return responseDto;
    }

    @Transactional
    public RentalReturnEventDto processReturn(Integer rentalId) {
        log.info("Processing return for rentalId: {}", rentalId);

        // 1. Verify rental exists
        RentalRecord existing = rentalRepository.findById(rentalId)
                .orElseThrow(() -> new RentalNotFoundException("Rental not found with ID: " + rentalId));

        // 2. If already returned, return the event without publishing duplicate
        if (existing.getReturnDate() != null) {
            log.warn("Rental with ID {} was already returned on {}", rentalId, existing.getReturnDate());
            return RentalReturnEventDto.builder()
                    .rentalId(existing.getRentalId())
                    .customerId(existing.getCustomerId().longValue())
                    .inventoryId(existing.getInventoryId().longValue())
                    .returnDate(existing.getReturnDate())
                    .build();
        }

        // 3. Update return_date
        LocalDateTime returnDate = LocalDateTime.now();
        RentalRecord updatedRecord = rentalRepository.updateReturnDate(rentalId, returnDate)
                .orElseThrow(() -> new RentalNotFoundException("Failed to update return for rental ID: " + rentalId));

        // 4. Build and publish return event
        RentalReturnEventDto returnEvent = RentalReturnEventDto.builder()
                .rentalId(rentalId)
                .customerId(updatedRecord.getCustomerId().longValue())
                .inventoryId(updatedRecord.getInventoryId().longValue())
                .returnDate(returnDate)
                .build();

        eventPublisher.publishRentalReturned(returnEvent);

        return returnEvent;
    }

    @Transactional(readOnly = true)
    public PagedResponse<RentalResponseDto> getCustomerRentalHistory(Long customerId, Pageable pageable) {
        if (customerId == null || customerId <= 0) {
            throw new IllegalArgumentException("Customer ID must be a positive number");
        }

        UInteger uCustomerId = UInteger.valueOf(customerId);

        int pageSize = pageable.getPageSize();
        int offset = pageable.getPageNumber() * pageSize;

        List<RentalResponseDto> rentals = rentalRepository.getCustomerRentalHistory(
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


