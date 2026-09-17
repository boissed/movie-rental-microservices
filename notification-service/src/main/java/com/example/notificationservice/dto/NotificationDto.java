package com.example.notificationservice.dto;

import lombok.Builder;
import java.time.LocalDateTime;

@Builder
public record NotificationDto(
    String id,
    Long customerId,
    Integer rentalId,
    String eventType,
    String recipient,
    String subject,
    String message,
    LocalDateTime createdAt
) {}
