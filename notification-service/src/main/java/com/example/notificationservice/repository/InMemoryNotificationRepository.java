package com.example.notificationservice.repository;

import com.example.notificationservice.dto.NotificationDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentLinkedDeque;

@Repository
public class InMemoryNotificationRepository implements NotificationRepository {

    private final ConcurrentLinkedDeque<NotificationDto> notifications = new ConcurrentLinkedDeque<>();

    @Override
    public NotificationDto save(NotificationDto notification) {
        notifications.addFirst(notification);
        return notification;
    }

    @Override
    public Page<NotificationDto> findAll(Pageable pageable) {
        List<NotificationDto> list = notifications.stream()
                .sorted(Comparator.comparing(NotificationDto::createdAt).reversed())
                .toList();

        int start = (int) pageable.getOffset();
        int end = Math.min(start + pageable.getPageSize(), list.size());

        List<NotificationDto> pagedContent = (start > list.size())
                ? List.of()
                : list.subList(start, end);

        return new PageImpl<>(pagedContent, pageable, list.size());
    }

    @Override
    public List<NotificationDto> findByCustomerId(Long customerId) {
        return notifications.stream()
                .filter(n -> customerId.equals(n.customerId()))
                .sorted(Comparator.comparing(NotificationDto::createdAt).reversed())
                .toList();
    }

    @Override
    public Optional<NotificationDto> findById(String id) {
        return notifications.stream()
                .filter(n -> n.id().equals(id))
                .findFirst();
    }
}
