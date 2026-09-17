package com.example.notificationservice.controller;

import com.example.notificationservice.dto.NotificationDto;
import com.example.notificationservice.dto.PagedResponse;
import com.example.notificationservice.exception.NotificationNotFoundException;
import com.example.notificationservice.repository.NotificationRepository;
import com.example.notificationservice.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;
    private final NotificationRepository notificationRepository;

    /**
     * GET /api/notifications - Paginated list of all notifications
     */
    @GetMapping
    public ResponseEntity<PagedResponse<NotificationDto>> getAllNotifications(@ParameterObject Pageable pageable) {
        PagedResponse<NotificationDto> notifications = notificationService.getAllNotifications(pageable);
        return ResponseEntity.ok(notifications);
    }

    /**
     * GET /api/notifications/customer/{customerId} - Notifications for a specific customer
     */
    @GetMapping("/customer/{customerId}")
    public ResponseEntity<List<NotificationDto>> getNotificationsByCustomerId(@PathVariable("customerId") Long customerId) {
        List<NotificationDto> notifications = notificationService.getNotificationsByCustomerId(customerId);
        return ResponseEntity.ok(notifications);
    }

    /**
     * GET /api/notifications/{id} - Notification by ID
     */
    @GetMapping("/{id}")
    public ResponseEntity<NotificationDto> getNotificationById(@PathVariable("id") String id) {
        return notificationRepository.findById(id)
                .map(ResponseEntity::ok)
                .orElseThrow(() -> new NotificationNotFoundException("Notification with ID " + id + " was not found"));
    }
}