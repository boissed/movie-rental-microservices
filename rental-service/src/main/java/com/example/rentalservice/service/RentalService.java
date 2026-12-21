package com.example.rentalservice.service;

import com.example.rentalservice.client.FilmClient;
import com.example.rentalservice.client.dto.FilmResponse;
import com.example.rentalservice.dto.PagedResponse;
import com.example.rentalservice.dto.RentalDto;
import com.example.rentalservice.dto.RentalRequestDto;
import com.example.rentalservice.event.RentalEventDto;
import com.example.rentalservice.event.RentalEventPublisher;
import com.example.rentalservice.event.RentalReturnEventDto;
import com.example.rentalservice.exception.InventoryNotAvailableException;
import com.example.rentalservice.exception.RentalNotFoundException;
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
    private final FilmClient filmClient;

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

        // 2. Insert rental record and map directly to DTO (includes filmId from inventory)
        LocalDateTime rentalDate = LocalDateTime.now();
        RentalDto created = rentalRepository.createRental(inventoryId, customerId, staffId, rentalDate);

        // 3. Resolve film title via film-service
        RentalDto responseDto = enrichWithFilmTitle(created);

        // 4. Publish rental created event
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
    public RentalReturnEventDto processReturn(Long rentalId) {
        log.info("Processing return for rentalId: {}", rentalId);

        if (rentalId == null || rentalId <= 0) {
            throw new IllegalArgumentException("Rental ID must not be null and must be a positive number");
        }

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
            throw new IllegalArgumentException("Customer ID must not be null and must be a positive number");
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

        // Enrich rentals with film titles from film-service
        List<RentalDto> enrichedRentals = rentals.stream()
                .map(this::enrichWithFilmTitle)
                .toList();

        int totalPages = (int) Math.ceil((double) total / pageSize);

        return new PagedResponse<>(
                enrichedRentals,
                new PagedResponse.PaginationMetadata(
                        pageable.getPageNumber() + 1,
                        pageSize,
                        total,
                        totalPages
                )
        );
    }

    private RentalDto enrichWithFilmTitle(RentalDto dto) {
        if (dto.filmId() == null) {
            return dto;
        }

        String filmTitle = filmClient.getFilmById(dto.filmId())
                .map(FilmResponse::title)
                .orElse(null);

        return RentalDto.builder()
                .rentalId(dto.rentalId())
                .rentalDate(dto.rentalDate())
                .inventoryId(dto.inventoryId())
                .filmId(dto.filmId())
                .filmTitle(filmTitle)
                .customerId(dto.customerId())
                .returnDate(dto.returnDate())
                .staffId(dto.staffId())
                .build();
    }
}