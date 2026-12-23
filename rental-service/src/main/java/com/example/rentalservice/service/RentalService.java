package com.example.rentalservice.service;

import com.example.rentalservice.client.CustomerClient;
import com.example.rentalservice.client.FilmClient;
import com.example.rentalservice.client.dto.CustomerResponse;
import com.example.rentalservice.client.dto.FilmResponse;
import com.example.rentalservice.dto.PagedResponse;
import com.example.rentalservice.dto.RentalDto;
import com.example.rentalservice.dto.RentalRequestDto;
import com.example.rentalservice.event.RentalEventDto;
import com.example.rentalservice.event.RentalReturnEventDto;
import com.example.rentalservice.exception.InventoryNotAvailableException;
import com.example.rentalservice.exception.RentalNotFoundException;
import com.example.rentalservice.repository.RentalRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jooq.types.UInteger;
import org.springframework.context.ApplicationEventPublisher;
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
    private final ApplicationEventPublisher eventPublisher;
    private final FilmClient filmClient;
    private final CustomerClient customerClient;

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

        // 4. Resolve customer email via customer-service
        String customerEmail = customerClient.getCustomerById(requestDto.customerId())
                .map(CustomerResponse::email)
                .orElse(null);

        // 5. Publish domain event (handled after database commit via @TransactionalEventListener)
        RentalEventDto event = RentalEventDto.builder()
                .rentalId(responseDto.rentalId())
                .customerId(requestDto.customerId())
                .customerEmail(customerEmail)
                .inventoryId(requestDto.inventoryId())
                .filmId(responseDto.filmId())
                .filmTitle(responseDto.filmTitle())
                .staffId(requestDto.staffId())
                .rentalDate(rentalDate)
                .build();
        eventPublisher.publishEvent(event);

        return responseDto;
    }

    @Transactional
    public RentalReturnEventDto processReturn(Long rentalId) {
        log.info("Processing return for rentalId: {}", rentalId);

        if (rentalId == null || rentalId <= 0) {
            throw new IllegalArgumentException("Rental ID must not be null and must be a positive number");
        }

        // 1. Verify rental exists (joined with inventory to obtain filmId)
        RentalDto existing = rentalRepository.findById(rentalId)
                .orElseThrow(() -> new RentalNotFoundException("Rental not found with ID: " + rentalId));

        // 2. Resolve metadata (film title and customer email)
        String filmTitle = resolveFilmTitle(existing.filmId());
        String customerEmail = customerClient.getCustomerById(existing.customerId())
                .map(CustomerResponse::email)
                .orElse(null);

        // 3. If already returned, return the event without publishing duplicate
        if (existing.returnDate() != null) {
            log.warn("Rental with ID {} was already returned on {}", rentalId, existing.returnDate());
            return RentalReturnEventDto.builder()
                    .rentalId(existing.rentalId())
                    .customerId(existing.customerId())
                    .customerEmail(customerEmail)
                    .inventoryId(existing.inventoryId())
                    .filmId(existing.filmId())
                    .filmTitle(filmTitle)
                    .returnDate(existing.returnDate())
                    .build();
        }

        // 4. Update return_date in DB
        LocalDateTime returnDate = LocalDateTime.now();
        RentalReturnEventDto returnEvent = rentalRepository.updateReturnDate(rentalId, returnDate)
                .orElseThrow(() -> new RentalNotFoundException("Failed to update return for rental ID: " + rentalId));

        // 5. Build enriched return event
        RentalReturnEventDto enrichedReturnEvent = RentalReturnEventDto.builder()
                .rentalId(returnEvent.rentalId())
                .customerId(returnEvent.customerId())
                .customerEmail(customerEmail)
                .inventoryId(returnEvent.inventoryId())
                .filmId(existing.filmId())
                .filmTitle(filmTitle)
                .returnDate(returnEvent.returnDate())
                .build();

        // 6. Publish domain event (handled after database commit via @TransactionalEventListener)
        eventPublisher.publishEvent(enrichedReturnEvent);
        return enrichedReturnEvent;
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

        String filmTitle = resolveFilmTitle(dto.filmId());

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

    private String resolveFilmTitle(Long filmId) {
        if (filmId == null) {
            return null;
        }
        return filmClient.getFilmById(filmId)
                .map(FilmResponse::title)
                .orElse(null);
    }
}