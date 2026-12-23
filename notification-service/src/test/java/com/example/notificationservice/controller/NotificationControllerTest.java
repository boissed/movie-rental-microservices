package com.example.notificationservice.controller;

import com.example.notificationservice.dto.NotificationDto;
import com.example.notificationservice.dto.PagedResponse;
import com.example.notificationservice.repository.NotificationRepository;
import com.example.notificationservice.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(NotificationController.class)
class NotificationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private NotificationService notificationService;

    @MockitoBean
    private NotificationRepository notificationRepository;

    // ==========================================
    // GET /api/notifications Tests
    // ==========================================

    @Test
    void getAllNotifications_ReturnsPagedResponse() throws Exception {
        // Arrange
        List<NotificationDto> notifications = List.of(
                NotificationDto.builder()
                        .id("uuid-1")
                        .customerId(1L)
                        .rentalId(101L)
                        .inventoryId(201L)
                        .filmId(10L)
                        .filmTitle("ACADEMY DINOSAUR")
                        .eventType("RENTAL_CREATED")
                        .recipient("customer1@example.com")
                        .subject("Rental Confirmation")
                        .message("Your rental was created")
                        .createdAt(LocalDateTime.now())
                        .build(),
                NotificationDto.builder()
                        .id("uuid-2")
                        .customerId(2L)
                        .rentalId(102L)
                        .inventoryId(202L)
                        .filmId(20L)
                        .filmTitle("ACE GOLDFINGER")
                        .eventType("RENTAL_RETURNED")
                        .recipient("customer2@example.com")
                        .subject("Return Confirmation")
                        .message("Your rental was returned")
                        .createdAt(LocalDateTime.now())
                        .build()
        );

        PagedResponse<NotificationDto> pagedResponse = new PagedResponse<>(
                notifications,
                new PagedResponse.PaginationMetadata(1, 20, 2L, 1)
        );

        when(notificationService.getAllNotifications(any(Pageable.class))).thenReturn(pagedResponse);

        // Act & Assert
        mockMvc.perform(get("/api/notifications"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[0].id").value("uuid-1"))
                .andExpect(jsonPath("$.data[0].filmTitle").value("ACADEMY DINOSAUR"))
                .andExpect(jsonPath("$.data[0].eventType").value("RENTAL_CREATED"))
                .andExpect(jsonPath("$.data[1].id").value("uuid-2"))
                .andExpect(jsonPath("$.data[1].filmTitle").value("ACE GOLDFINGER"))
                .andExpect(jsonPath("$.data[1].eventType").value("RENTAL_RETURNED"))
                .andExpect(jsonPath("$.pagination.page").value(1))
                .andExpect(jsonPath("$.pagination.size").value(20))
                .andExpect(jsonPath("$.pagination.total").value(2))
                .andExpect(jsonPath("$.pagination.totalPages").value(1));

        verify(notificationService).getAllNotifications(any(Pageable.class));
    }

    // ==========================================
    // GET /api/notifications/customer/{customerId} Tests
    // ==========================================

    @Test
    void getNotificationsByCustomerId_WithValidCustomerId_ReturnsList() throws Exception {
        // Arrange
        Long customerId = 1L;
        List<NotificationDto> notifications = List.of(
                NotificationDto.builder()
                        .id("uuid-1")
                        .customerId(customerId)
                        .rentalId(101L)
                        .inventoryId(201L)
                        .filmId(10L)
                        .filmTitle("ACADEMY DINOSAUR")
                        .eventType("RENTAL_CREATED")
                        .recipient("customer1@example.com")
                        .subject("Rental Confirmation")
                        .message("Your rental was created")
                        .createdAt(LocalDateTime.now())
                        .build()
        );

        when(notificationService.getNotificationsByCustomerId(customerId)).thenReturn(notifications);

        // Act & Assert
        mockMvc.perform(get("/api/notifications/customer/{customerId}", customerId))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value("uuid-1"))
                .andExpect(jsonPath("$[0].customerId").value(1))
                .andExpect(jsonPath("$[0].filmTitle").value("ACADEMY DINOSAUR"));

        verify(notificationService).getNotificationsByCustomerId(customerId);
    }

    // ==========================================
    // GET /api/notifications/{id} Tests
    // ==========================================

    @Test
    void getNotificationById_WithExistingId_ReturnsNotification() throws Exception {
        // Arrange
        String notificationId = "uuid-123";
        NotificationDto notification = NotificationDto.builder()
                .id(notificationId)
                .customerId(1L)
                .rentalId(101L)
                .inventoryId(201L)
                .filmId(10L)
                .filmTitle("ACADEMY DINOSAUR")
                .eventType("RENTAL_CREATED")
                .recipient("customer1@example.com")
                .subject("Rental Confirmation")
                .message("Your rental was created")
                .createdAt(LocalDateTime.now())
                .build();

        when(notificationRepository.findById(notificationId)).thenReturn(Optional.of(notification));

        // Act & Assert
        mockMvc.perform(get("/api/notifications/{id}", notificationId))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(notificationId))
                .andExpect(jsonPath("$.rentalId").value(101L))
                .andExpect(jsonPath("$.filmTitle").value("ACADEMY DINOSAUR"))
                .andExpect(jsonPath("$.recipient").value("customer1@example.com"));

        verify(notificationRepository).findById(notificationId);
    }

    @Test
    void getNotificationById_WithNonExistentId_ReturnsNotFound() throws Exception {
        // Arrange
        String notificationId = "non-existent-id";
        when(notificationRepository.findById(notificationId)).thenReturn(Optional.empty());

        // Act & Assert
        mockMvc.perform(get("/api/notifications/{id}", notificationId))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Notification with ID " + notificationId + " was not found"));

        verify(notificationRepository).findById(notificationId);
    }
}