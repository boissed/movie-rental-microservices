package com.example.notificationservice.dto;

import lombok.Builder;
import java.time.LocalDateTime;

@Builder
public record NotificationDto(
        String id,
        Long customerId,
        Long rentalId,
        Long inventoryId,
        Long filmId,
        String filmTitle,
        String eventType,
        String recipient,
        String subject,
        String message,
        LocalDateTime createdAt
) {}