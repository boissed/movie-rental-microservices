package com.example.notificationservice.service;

import com.example.notificationservice.dto.NotificationDto;
import com.example.notificationservice.dto.PagedResponse;
import com.example.notificationservice.dto.RentalEventDto;
import com.example.notificationservice.dto.RentalReturnEventDto;
import com.example.notificationservice.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public NotificationDto processRentalCreated(RentalEventDto event) {
        log.info("Received RentalCreatedEvent: Rental ID={}, Customer ID={}, Inventory ID={}",
                event.rentalId(), event.customerId(), event.inventoryId());

        String message = String.format(
                "Dear Customer %d, your rental #%d for item #%d was successfully registered on %s.",
                event.customerId(), event.rentalId(), event.inventoryId(), event.rentalDate()
        );

        NotificationDto notification = NotificationDto.builder()
                .id(UUID.randomUUID().toString())
                .customerId(event.customerId())
                .rentalId(event.rentalId())
                .eventType("RENTAL_CREATED")
                .recipient("customer_" + event.customerId() + "@sakilacustomer.org")
                .subject("Rental Confirmation - Rental #" + event.rentalId())
                .message(message)
                .createdAt(LocalDateTime.now())
                .build();

        sendSimulatedEmail(notification);
        return notificationRepository.save(notification);
    }

    public NotificationDto processRentalReturned(RentalReturnEventDto event) {
        log.info("Received RentalReturnEvent: Rental ID={}, Customer ID={}, Return Date={}",
                event.rentalId(), event.customerId(), event.returnDate());

        String message = String.format(
                "Dear Customer %d, item #%d for rental #%d has been returned successfully on %s. Thank you!",
                event.customerId(), event.inventoryId(), event.rentalId(), event.returnDate()
        );

        NotificationDto notification = NotificationDto.builder()
                .id(UUID.randomUUID().toString())
                .customerId(event.customerId())
                .rentalId(event.rentalId())
                .eventType("RENTAL_RETURNED")
                .recipient("customer_" + event.customerId() + "@sakilacustomer.org")
                .subject("Rental Return Confirmation - Rental #" + event.rentalId())
                .message(message)
                .createdAt(LocalDateTime.now())
                .build();

        sendSimulatedEmail(notification);
        return notificationRepository.save(notification);
    }

    public PagedResponse<NotificationDto> getAllNotifications(Pageable pageable) {
        Page<NotificationDto> page = notificationRepository.findAll(pageable);
        return new PagedResponse<>(
                page.getContent(),
                new PagedResponse.PaginationMetadata(
                        page.getNumber() + 1,      // Convert 0-indexed Spring Page back to 1-indexed output
                        page.getSize(),
                        page.getTotalElements(),
                        page.getTotalPages()
                )
        );
    }

    public List<NotificationDto> getNotificationsByCustomerId(Long customerId) {
        return notificationRepository.findByCustomerId(customerId);
    }

    private void sendSimulatedEmail(NotificationDto notification) {
        log.info("========== [SIMULATED EMAIL DISPATCH] ==========");
        log.info("To: {}", notification.recipient());
        log.info("Subject: {}", notification.subject());
        log.info("Body: {}", notification.message());
        log.info("================================================");
    }
}