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
        log.info("Received RentalCreatedEvent: Rental ID={}, Customer ID={}, Email={}, Inventory ID={}, Film ID={}, Film Title='{}'",
                event.rentalId(), event.customerId(), event.customerEmail(), event.inventoryId(), event.filmId(), event.filmTitle());

        String itemDescription = (event.filmTitle() != null && !event.filmTitle().isBlank())
                ? String.format("'%s' (item #%d)", event.filmTitle(), event.inventoryId())
                : String.format("item #%d", event.inventoryId());

        String recipient = resolveRecipient(event.customerEmail());

        String message = String.format(
                "Dear Customer %d, your rental #%d for %s was successfully registered on %s.",
                event.customerId(), event.rentalId(), itemDescription, event.rentalDate()
        );

        NotificationDto notification = NotificationDto.builder()
                .id(UUID.randomUUID().toString())
                .customerId(event.customerId())
                .rentalId(event.rentalId())
                .inventoryId(event.inventoryId())
                .filmId(event.filmId())
                .filmTitle(event.filmTitle())
                .eventType("RENTAL_CREATED")
                .recipient(recipient)
                .subject("Rental Confirmation - Rental #" + event.rentalId())
                .message(message)
                .createdAt(LocalDateTime.now())
                .build();

        sendSimulatedEmail(notification);
        return notificationRepository.save(notification);
    }

    public NotificationDto processRentalReturned(RentalReturnEventDto event) {
        log.info("Received RentalReturnEvent: Rental ID={}, Customer ID={}, Email={}, Inventory ID={}, Film ID={}, Film Title='{}', Return Date={}",
                event.rentalId(), event.customerId(), event.customerEmail(), event.inventoryId(), event.filmId(), event.filmTitle(), event.returnDate());

        String itemDescription = (event.filmTitle() != null && !event.filmTitle().isBlank())
                ? String.format("'%s' (item #%d)", event.filmTitle(), event.inventoryId())
                : String.format("item #%d", event.inventoryId());

        String recipient = resolveRecipient(event.customerEmail());

        String message = String.format(
                "Dear Customer %d, %s for rental #%d has been returned successfully on %s. Thank you!",
                event.customerId(), itemDescription, event.rentalId(), event.returnDate()
        );

        NotificationDto notification = NotificationDto.builder()
                .id(UUID.randomUUID().toString())
                .customerId(event.customerId())
                .rentalId(event.rentalId())
                .inventoryId(event.inventoryId())
                .filmId(event.filmId())
                .filmTitle(event.filmTitle())
                .eventType("RENTAL_RETURNED")
                .recipient(recipient)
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

    private String resolveRecipient(String customerEmail) {
        return (customerEmail != null && !customerEmail.isBlank()) ? customerEmail : null;
    }

    private void sendSimulatedEmail(NotificationDto notification) {
        log.info("========== [SIMULATED EMAIL DISPATCH] ==========");
        log.info("To: {}", notification.recipient() != null ? notification.recipient() : "[NO RECIPIENT EMAIL]");
        log.info("Subject: {}", notification.subject());
        log.info("Body: {}", notification.message());
        log.info("================================================");
    }
}