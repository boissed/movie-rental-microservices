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
import org.jooq.types.UInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RentalServiceTest {

    @Mock
    private RentalRepository rentalRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private FilmClient filmClient;

    @Mock
    private CustomerClient customerClient;

    @InjectMocks
    private RentalService rentalService;

    // ==========================================
    // createRental Tests
    // ==========================================

    @Test
    void createRental_WhenInventoryAvailable_CreatesRentalAndPublishesEnrichedEvent() {
        // Arrange
        RentalRequestDto requestDto = new RentalRequestDto(1L, 2L, 3L);
        UInteger inventoryId = UInteger.valueOf(1L);
        UInteger customerId = UInteger.valueOf(2L);
        UInteger staffId = UInteger.valueOf(3L);
        LocalDateTime rentalDate = LocalDateTime.of(2026, 1, 15, 10, 0);

        RentalDto repoResponse = new RentalDto(
                100L,
                rentalDate,
                1L,
                10L,
                null,
                2L,
                null,
                3L
        );

        FilmResponse filmResponse = new FilmResponse(
                10L,
                "ACADEMY DINOSAUR",
                "Description",
                2006,
                86,
                new BigDecimal("0.99"),
                "PG"
        );

        CustomerResponse customerResponse = new CustomerResponse(
                2L, 1L, "MARY", "SMITH", "MARY.SMITH@sakilacustomer.org", true
        );

        when(rentalRepository.isInventoryAvailable(inventoryId)).thenReturn(true);
        when(rentalRepository.createRental(eq(inventoryId), eq(customerId), eq(staffId), any(LocalDateTime.class)))
                .thenReturn(repoResponse);
        when(filmClient.getFilmById(10L)).thenReturn(Optional.of(filmResponse));
        when(customerClient.getCustomerById(2L)).thenReturn(Optional.of(customerResponse));

        // Act
        RentalDto result = rentalService.createRental(requestDto);

        // Assert
        assertNotNull(result);
        assertEquals(100L, result.rentalId());
        assertEquals(1L, result.inventoryId());
        assertEquals(10L, result.filmId());
        assertEquals("ACADEMY DINOSAUR", result.filmTitle());
        assertEquals(2L, result.customerId());
        assertEquals(3L, result.staffId());
        assertEquals(rentalDate, result.rentalDate());
        assertNull(result.returnDate());

        verify(rentalRepository).isInventoryAvailable(inventoryId);
        verify(rentalRepository).createRental(eq(inventoryId), eq(customerId), eq(staffId), any(LocalDateTime.class));
        verify(filmClient).getFilmById(10L);
        verify(customerClient).getCustomerById(2L);

        // Verify enriched event publishing via ApplicationEventPublisher
        ArgumentCaptor<RentalEventDto> eventCaptor = ArgumentCaptor.forClass(RentalEventDto.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        RentalEventDto publishedEvent = eventCaptor.getValue();
        assertEquals(100L, publishedEvent.rentalId());
        assertEquals(2L, publishedEvent.customerId());
        assertEquals("MARY.SMITH@sakilacustomer.org", publishedEvent.customerEmail());
        assertEquals(1L, publishedEvent.inventoryId());
        assertEquals(10L, publishedEvent.filmId());
        assertEquals("ACADEMY DINOSAUR", publishedEvent.filmTitle());
        assertEquals(3L, publishedEvent.staffId());
        assertNotNull(publishedEvent.rentalDate());
    }

    @Test
    void createRental_WhenInventoryNotAvailable_ThrowsInventoryNotAvailableException() {
        // Arrange
        RentalRequestDto requestDto = new RentalRequestDto(1L, 2L, 3L);
        UInteger inventoryId = UInteger.valueOf(1L);

        when(rentalRepository.isInventoryAvailable(inventoryId)).thenReturn(false);

        // Act & Assert
        InventoryNotAvailableException exception = assertThrows(
                InventoryNotAvailableException.class,
                () -> rentalService.createRental(requestDto)
        );

        assertEquals("Inventory item with ID 1 is currently rented out.", exception.getMessage());
        verify(rentalRepository).isInventoryAvailable(inventoryId);
        verify(rentalRepository, never()).createRental(any(), any(), any(), any());
        verifyNoInteractions(eventPublisher);
        verifyNoInteractions(filmClient);
        verifyNoInteractions(customerClient);
    }

    // ==========================================
    // processReturn Tests
    // ==========================================

    @Test
    void processReturn_WithValidActiveRental_UpdatesReturnDateAndPublishesEnrichedEvent() {
        // Arrange
        Long rentalId = 100L;
        RentalDto existingRental = new RentalDto(
                rentalId,
                LocalDateTime.of(2026, 1, 15, 10, 0),
                1L,
                10L,
                "ACADEMY DINOSAUR",
                2L,
                null,
                3L
        );

        LocalDateTime returnDate = LocalDateTime.of(2026, 1, 15, 12, 0);
        RentalReturnEventDto updatedEventDto = new RentalReturnEventDto(
                rentalId,
                2L,
                null,
                1L,
                null,
                null,
                returnDate
        );

        CustomerResponse customerResponse = new CustomerResponse(
                2L, 1L, "MARY", "SMITH", "MARY.SMITH@sakilacustomer.org", true
        );
        FilmResponse filmResponse = new FilmResponse(
                10L, "ACADEMY DINOSAUR", null, null, null, null, null
        );

        when(rentalRepository.findById(rentalId)).thenReturn(Optional.of(existingRental));
        when(rentalRepository.updateReturnDate(eq(rentalId), any(LocalDateTime.class)))
                .thenReturn(Optional.of(updatedEventDto));
        when(customerClient.getCustomerById(2L)).thenReturn(Optional.of(customerResponse));
        when(filmClient.getFilmById(10L)).thenReturn(Optional.of(filmResponse));

        // Act
        RentalReturnEventDto result = rentalService.processReturn(rentalId);

        // Assert
        assertNotNull(result);
        assertEquals(rentalId, result.rentalId());
        assertEquals(2L, result.customerId());
        assertEquals("MARY.SMITH@sakilacustomer.org", result.customerEmail());
        assertEquals(1L, result.inventoryId());
        assertEquals(10L, result.filmId());
        assertEquals("ACADEMY DINOSAUR", result.filmTitle());
        assertEquals(returnDate, result.returnDate());

        verify(rentalRepository).findById(rentalId);
        verify(rentalRepository).updateReturnDate(eq(rentalId), any(LocalDateTime.class));
        verify(customerClient).getCustomerById(2L);
        verify(filmClient).getFilmById(10L);

        ArgumentCaptor<RentalReturnEventDto> eventCaptor = ArgumentCaptor.forClass(RentalReturnEventDto.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        RentalReturnEventDto publishedEvent = eventCaptor.getValue();
        assertEquals(rentalId, publishedEvent.rentalId());
        assertEquals(2L, publishedEvent.customerId());
        assertEquals("MARY.SMITH@sakilacustomer.org", publishedEvent.customerEmail());
        assertEquals(1L, publishedEvent.inventoryId());
        assertEquals(10L, publishedEvent.filmId());
        assertEquals("ACADEMY DINOSAUR", publishedEvent.filmTitle());
        assertEquals(returnDate, publishedEvent.returnDate());
    }

    @Test
    void processReturn_WhenAlreadyReturned_ReturnsEventWithoutPublishingAgain() {
        // Arrange
        Long rentalId = 100L;
        LocalDateTime pastReturnDate = LocalDateTime.of(2026, 1, 15, 12, 0);
        RentalDto existingRental = new RentalDto(
                rentalId,
                LocalDateTime.of(2026, 1, 15, 10, 0),
                1L,
                10L,
                "ACADEMY DINOSAUR",
                2L,
                pastReturnDate,
                3L
        );

        CustomerResponse customerResponse = new CustomerResponse(
                2L, 1L, "MARY", "SMITH", "MARY.SMITH@sakilacustomer.org", true
        );
        FilmResponse filmResponse = new FilmResponse(
                10L, "ACADEMY DINOSAUR", null, null, null, null, null
        );

        when(rentalRepository.findById(rentalId)).thenReturn(Optional.of(existingRental));
        when(customerClient.getCustomerById(2L)).thenReturn(Optional.of(customerResponse));
        when(filmClient.getFilmById(10L)).thenReturn(Optional.of(filmResponse));

        // Act
        RentalReturnEventDto result = rentalService.processReturn(rentalId);

        // Assert
        assertNotNull(result);
        assertEquals(rentalId, result.rentalId());
        assertEquals(2L, result.customerId());
        assertEquals("MARY.SMITH@sakilacustomer.org", result.customerEmail());
        assertEquals(1L, result.inventoryId());
        assertEquals(10L, result.filmId());
        assertEquals("ACADEMY DINOSAUR", result.filmTitle());
        assertEquals(pastReturnDate, result.returnDate());

        verify(rentalRepository).findById(rentalId);
        verify(rentalRepository, never()).updateReturnDate(any(), any());
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void processReturn_WhenRentalNotFound_ThrowsRentalNotFoundException() {
        // Arrange
        Long rentalId = 999L;
        when(rentalRepository.findById(rentalId)).thenReturn(Optional.empty());

        // Act & Assert
        RentalNotFoundException exception = assertThrows(
                RentalNotFoundException.class,
                () -> rentalService.processReturn(rentalId)
        );

        assertEquals("Rental not found with ID: 999", exception.getMessage());
        verify(rentalRepository).findById(rentalId);
        verify(rentalRepository, never()).updateReturnDate(any(), any());
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void processReturn_WhenUpdateFails_ThrowsRentalNotFoundException() {
        // Arrange
        Long rentalId = 100L;
        RentalDto existingRental = new RentalDto(
                rentalId,
                LocalDateTime.of(2026, 1, 15, 10, 0),
                1L,
                10L,
                "ACADEMY DINOSAUR",
                2L,
                null,
                3L
        );

        when(rentalRepository.findById(rentalId)).thenReturn(Optional.of(existingRental));
        when(rentalRepository.updateReturnDate(eq(rentalId), any(LocalDateTime.class)))
                .thenReturn(Optional.empty());
        when(filmClient.getFilmById(10L)).thenReturn(Optional.empty());
        when(customerClient.getCustomerById(2L)).thenReturn(Optional.empty());

        // Act & Assert
        RentalNotFoundException exception = assertThrows(
                RentalNotFoundException.class,
                () -> rentalService.processReturn(rentalId)
        );

        assertEquals("Failed to update return for rental ID: 100", exception.getMessage());
        verify(rentalRepository).findById(rentalId);
        verify(rentalRepository).updateReturnDate(eq(rentalId), any(LocalDateTime.class));
        verifyNoInteractions(eventPublisher);
    }

    // ==========================================
    // getCustomerRentalHistory Tests
    // ==========================================

    @Test
    void getCustomerRentalHistory_WithValidCustomerId_ReturnsPagedResponseEnrichedWithFilmTitle() {
        // Arrange
        Long customerId = 1L;
        UInteger uCustomerId = UInteger.valueOf(customerId);
        Pageable pageable = PageRequest.of(0, 20, Sort.by("rentalDate").descending());
        long totalCount = 45L;

        List<RentalDto> rentals = List.of(
                new RentalDto(101L, LocalDateTime.now(), 1L, 10L, null, customerId, null, 1L),
                new RentalDto(102L, LocalDateTime.now(), 2L, 20L, null, customerId, null, 1L)
        );

        when(rentalRepository.getCustomerRentalHistory(uCustomerId, 0, 20, pageable.getSort()))
                .thenReturn(rentals);
        when(rentalRepository.countByCustomerId(uCustomerId)).thenReturn(totalCount);
        when(filmClient.getFilmById(10L)).thenReturn(Optional.of(new FilmResponse(10L, "ACADEMY DINOSAUR", null, null, null, null, null)));
        when(filmClient.getFilmById(20L)).thenReturn(Optional.of(new FilmResponse(20L, "ACE GOLDFINGER", null, null, null, null, null)));

        // Act
        PagedResponse<RentalDto> result = rentalService.getCustomerRentalHistory(customerId, pageable);

        // Assert
        assertNotNull(result);
        assertEquals(2, result.data().size());
        assertEquals("ACADEMY DINOSAUR", result.data().get(0).filmTitle());
        assertEquals(10L, result.data().get(0).filmId());
        assertEquals("ACE GOLDFINGER", result.data().get(1).filmTitle());
        assertEquals(20L, result.data().get(1).filmId());
        assertEquals(1, result.pagination().page());          // 1-based index (0 + 1)
        assertEquals(20, result.pagination().size());
        assertEquals(totalCount, result.pagination().total());
        assertEquals(3, result.pagination().totalPages());    // ceil(45 / 20) = 3

        verify(rentalRepository).getCustomerRentalHistory(uCustomerId, 0, 20, pageable.getSort());
        verify(rentalRepository).countByCustomerId(uCustomerId);
        verify(filmClient).getFilmById(10L);
        verify(filmClient).getFilmById(20L);
    }

    @Test
    void getCustomerRentalHistory_WithPage2Size10_CalculatesCorrectOffset() {
        // Arrange
        Long customerId = 5L;
        UInteger uCustomerId = UInteger.valueOf(customerId);
        Pageable pageable = PageRequest.of(2, 10, Sort.by("rentalId").ascending()); // page 2, size 10 => offset 20
        long totalCount = 25L;

        List<RentalDto> rentals = List.of(
                new RentalDto(121L, LocalDateTime.now(), 10L, 30L, null, customerId, null, 1L)
        );

        when(rentalRepository.getCustomerRentalHistory(uCustomerId, 20, 10, pageable.getSort()))
                .thenReturn(rentals);
        when(rentalRepository.countByCustomerId(uCustomerId)).thenReturn(totalCount);
        when(filmClient.getFilmById(30L)).thenReturn(Optional.empty()); // Fallback to null title

        // Act
        PagedResponse<RentalDto> result = rentalService.getCustomerRentalHistory(customerId, pageable);

        // Assert
        assertNotNull(result);
        assertEquals(1, result.data().size());
        assertEquals(30L, result.data().get(0).filmId());
        assertNull(result.data().get(0).filmTitle());
        assertEquals(3, result.pagination().page());          // 1-based index (2 + 1)
        assertEquals(10, result.pagination().size());
        assertEquals(totalCount, result.pagination().total());
        assertEquals(3, result.pagination().totalPages());    // ceil(25 / 10) = 3

        verify(rentalRepository).getCustomerRentalHistory(uCustomerId, 20, 10, pageable.getSort());
        verify(rentalRepository).countByCustomerId(uCustomerId);
    }

    @Test
    void getCustomerRentalHistory_WithNoRentals_ReturnsEmptyPagedResponse() {
        // Arrange
        long customerId = 10L;
        UInteger uCustomerId = UInteger.valueOf(customerId);
        Pageable pageable = PageRequest.of(0, 20);

        when(rentalRepository.getCustomerRentalHistory(uCustomerId, 0, 20, pageable.getSort()))
                .thenReturn(List.of());
        when(rentalRepository.countByCustomerId(uCustomerId)).thenReturn(0L);

        // Act
        PagedResponse<RentalDto> result = rentalService.getCustomerRentalHistory(customerId, pageable);

        // Assert
        assertNotNull(result);
        assertTrue(result.data().isEmpty());
        assertEquals(0L, result.pagination().total());
        assertEquals(0, result.pagination().totalPages());

        verify(rentalRepository).getCustomerRentalHistory(uCustomerId, 0, 20, pageable.getSort());
        verify(rentalRepository).countByCustomerId(uCustomerId);
        verifyNoInteractions(filmClient);
    }

    @Test
    void getCustomerRentalHistory_WithNullCustomerId_ThrowsIllegalArgumentException() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 20);

        // Act & Assert
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> rentalService.getCustomerRentalHistory(null, pageable)
        );

        assertEquals("Customer ID must not be null and must be a positive number", exception.getMessage());
        verifyNoInteractions(rentalRepository);
    }

    @Test
    void getCustomerRentalHistory_WithZeroCustomerId_ThrowsIllegalArgumentException() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 20);

        // Act & Assert
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> rentalService.getCustomerRentalHistory(0L, pageable)
        );

        assertEquals("Customer ID must not be null and must be a positive number", exception.getMessage());
        verifyNoInteractions(rentalRepository);
    }

    @Test
    void getCustomerRentalHistory_WithNegativeCustomerId_ThrowsIllegalArgumentException() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 20);

        // Act & Assert
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> rentalService.getCustomerRentalHistory(-1L, pageable)
        );

        assertEquals("Customer ID must not be null and must be a positive number", exception.getMessage());
        verifyNoInteractions(rentalRepository);
    }
}