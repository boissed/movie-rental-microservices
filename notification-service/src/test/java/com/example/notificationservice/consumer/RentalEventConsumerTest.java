package com.example.notificationservice.consumer;

import com.example.notificationservice.dto.RentalEventDto;
import com.example.notificationservice.dto.RentalReturnEventDto;
import com.example.notificationservice.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class RentalEventConsumerTest {

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private RentalEventConsumer rentalEventConsumer;

    @Test
    void handleRentalCreated_DelegatesToNotificationService() {
        // Arrange
        RentalEventDto event = RentalEventDto.builder()
                .rentalId(100L)
                .customerId(1L)
                .customerEmail("customer1@example.com")
                .inventoryId(200L)
                .filmId(10L)
                .filmTitle("ACADEMY DINOSAUR")
                .staffId(1L)
                .rentalDate(LocalDateTime.now())
                .build();

        // Act
        rentalEventConsumer.handleRentalCreated(event);

        // Assert
        verify(notificationService).processRentalCreated(event);
    }

    @Test
    void handleRentalReturned_DelegatesToNotificationService() {
        // Arrange
        RentalReturnEventDto event = RentalReturnEventDto.builder()
                .rentalId(100L)
                .customerId(1L)
                .customerEmail("customer1@example.com")
                .inventoryId(200L)
                .filmId(10L)
                .filmTitle("ACADEMY DINOSAUR")
                .returnDate(LocalDateTime.now())
                .build();

        // Act
        rentalEventConsumer.handleRentalReturned(event);

        // Assert
        verify(notificationService).processRentalReturned(event);
    }
}