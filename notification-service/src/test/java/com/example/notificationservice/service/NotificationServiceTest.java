package com.example.notificationservice.service;

import com.example.notificationservice.dto.NotificationDto;
import com.example.notificationservice.dto.PagedResponse;
import com.example.notificationservice.dto.RentalEventDto;
import com.example.notificationservice.dto.RentalReturnEventDto;
import com.example.notificationservice.repository.NotificationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository notificationRepository;

    @InjectMocks
    private NotificationService notificationService;

    // ==========================================
    // processRentalCreated Tests
    // ==========================================

    @Test
    void processRentalCreated_WithValidEventAndEmail_SavesAndReturnsNotification() {
        // Arrange
        LocalDateTime rentalDate = LocalDateTime.of(2026, 1, 15, 10, 0);
        RentalEventDto event = RentalEventDto.builder()
                .rentalId(100L)
                .customerId(1L)
                .customerEmail("customer1@example.com")
                .inventoryId(200L)
                .filmId(10L)
                .filmTitle("ACADEMY DINOSAUR")
                .staffId(1L)
                .rentalDate(rentalDate)
                .build();

        when(notificationRepository.save(any(NotificationDto.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        NotificationDto result = notificationService.processRentalCreated(event);

        // Assert
        assertNotNull(result);
        assertNotNull(result.id());
        assertEquals(1L, result.customerId());
        assertEquals(100L, result.rentalId());
        assertEquals(200L, result.inventoryId());
        assertEquals(10L, result.filmId());
        assertEquals("ACADEMY DINOSAUR", result.filmTitle());
        assertEquals("RENTAL_CREATED", result.eventType());
        assertEquals("customer1@example.com", result.recipient());
        assertEquals("Rental Confirmation - Rental #100", result.subject());
        assertTrue(result.message().contains("rental #100 for 'ACADEMY DINOSAUR' (item #200) was successfully registered"));
        assertNotNull(result.createdAt());

        ArgumentCaptor<NotificationDto> captor = ArgumentCaptor.forClass(NotificationDto.class);
        verify(notificationRepository).save(captor.capture());
        assertEquals("RENTAL_CREATED", captor.getValue().eventType());
        assertEquals("customer1@example.com", captor.getValue().recipient());
        assertEquals("ACADEMY DINOSAUR", captor.getValue().filmTitle());
    }

    @Test
    void processRentalCreated_WithoutEmailAndFilmTitle_SetsNullRecipientAndFallbackMessage() {
        // Arrange
        LocalDateTime rentalDate = LocalDateTime.of(2026, 1, 15, 10, 0);
        RentalEventDto event = RentalEventDto.builder()
                .rentalId(100L)
                .customerId(1L)
                .customerEmail(null)
                .inventoryId(200L)
                .filmId(null)
                .filmTitle(null)
                .staffId(1L)
                .rentalDate(rentalDate)
                .build();

        when(notificationRepository.save(any(NotificationDto.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        NotificationDto result = notificationService.processRentalCreated(event);

        // Assert
        assertNotNull(result);
        assertNull(result.recipient());
        assertNull(result.filmId());
        assertNull(result.filmTitle());
        assertTrue(result.message().contains("rental #100 for item #200 was successfully registered"));
    }

    // ==========================================
    // processRentalReturned Tests
    // ==========================================

    @Test
    void processRentalReturned_WithValidEventAndEmail_SavesAndReturnsNotification() {
        // Arrange
        LocalDateTime returnDate = LocalDateTime.of(2026, 1, 20, 14, 30);
        RentalReturnEventDto event = RentalReturnEventDto.builder()
                .rentalId(100L)
                .customerId(1L)
                .customerEmail("customer1@example.com")
                .inventoryId(200L)
                .filmId(10L)
                .filmTitle("ACADEMY DINOSAUR")
                .returnDate(returnDate)
                .build();

        when(notificationRepository.save(any(NotificationDto.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        NotificationDto result = notificationService.processRentalReturned(event);

        // Assert
        assertNotNull(result);
        assertNotNull(result.id());
        assertEquals(1L, result.customerId());
        assertEquals(100L, result.rentalId());
        assertEquals(200L, result.inventoryId());
        assertEquals(10L, result.filmId());
        assertEquals("ACADEMY DINOSAUR", result.filmTitle());
        assertEquals("RENTAL_RETURNED", result.eventType());
        assertEquals("customer1@example.com", result.recipient());
        assertEquals("Rental Return Confirmation - Rental #100", result.subject());
        assertTrue(result.message().contains("'ACADEMY DINOSAUR' (item #200) for rental #100 has been returned successfully"));
        assertNotNull(result.createdAt());

        ArgumentCaptor<NotificationDto> captor = ArgumentCaptor.forClass(NotificationDto.class);
        verify(notificationRepository).save(captor.capture());
        assertEquals("RENTAL_RETURNED", captor.getValue().eventType());
        assertEquals("customer1@example.com", captor.getValue().recipient());
        assertEquals("ACADEMY DINOSAUR", captor.getValue().filmTitle());
    }

    @Test
    void processRentalReturned_WithoutEmailAndFilmTitle_SetsNullRecipientAndFallbackMessage() {
        // Arrange
        LocalDateTime returnDate = LocalDateTime.of(2026, 1, 20, 14, 30);
        RentalReturnEventDto event = RentalReturnEventDto.builder()
                .rentalId(100L)
                .customerId(1L)
                .customerEmail(null)
                .inventoryId(200L)
                .filmId(null)
                .filmTitle(null)
                .returnDate(returnDate)
                .build();

        when(notificationRepository.save(any(NotificationDto.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        NotificationDto result = notificationService.processRentalReturned(event);

        // Assert
        assertNotNull(result);
        assertNull(result.recipient());
        assertNull(result.filmId());
        assertNull(result.filmTitle());
        assertTrue(result.message().contains("item #200 for rental #100 has been returned successfully"));
    }

    // ==========================================
    // getAllNotifications Tests
    // ==========================================

    @Test
    void getAllNotifications_ReturnsPagedResponseWith1BasedIndex() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        List<NotificationDto> notifications = List.of(
                NotificationDto.builder().id("1").customerId(1L).rentalId(100L).inventoryId(200L).filmId(10L).filmTitle("ACADEMY DINOSAUR").eventType("RENTAL_CREATED").build(),
                NotificationDto.builder().id("2").customerId(2L).rentalId(101L).inventoryId(201L).filmId(20L).filmTitle("ACE GOLDFINGER").eventType("RENTAL_RETURNED").build()
        );
        Page<NotificationDto> page = new PageImpl<>(notifications, pageable, 25);

        when(notificationRepository.findAll(pageable)).thenReturn(page);

        // Act
        PagedResponse<NotificationDto> result = notificationService.getAllNotifications(pageable);

        // Assert
        assertNotNull(result);
        assertEquals(2, result.data().size());
        assertEquals(1, result.pagination().page());       // 1-based index (0 + 1)
        assertEquals(10, result.pagination().size());
        assertEquals(25L, result.pagination().total());
        assertEquals(3, result.pagination().totalPages()); // ceil(25 / 10) = 3

        verify(notificationRepository).findAll(pageable);
    }

    // ==========================================
    // getNotificationsByCustomerId Tests
    // ==========================================

    @Test
    void getNotificationsByCustomerId_WithExistingCustomer_ReturnsList() {
        // Arrange
        Long customerId = 1L;
        List<NotificationDto> notifications = List.of(
                NotificationDto.builder().id("1").customerId(customerId).rentalId(100L).inventoryId(200L).filmId(10L).filmTitle("ACADEMY DINOSAUR").eventType("RENTAL_CREATED").build()
        );

        when(notificationRepository.findByCustomerId(customerId)).thenReturn(notifications);

        // Act
        List<NotificationDto> result = notificationService.getNotificationsByCustomerId(customerId);

        // Assert
        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals(customerId, result.get(0).customerId());

        verify(notificationRepository).findByCustomerId(customerId);
    }
}