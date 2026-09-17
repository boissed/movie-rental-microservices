package com.example.notificationservice.repository;

import com.example.notificationservice.dto.NotificationDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

public interface NotificationRepository {
    NotificationDto save(NotificationDto notification);
    Page<NotificationDto> findAll(Pageable pageable);
    List<NotificationDto> findByCustomerId(Long customerId);
    Optional<NotificationDto> findById(String id);
}
