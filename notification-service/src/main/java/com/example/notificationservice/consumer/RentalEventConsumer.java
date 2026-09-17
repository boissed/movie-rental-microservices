package com.example.notificationservice.consumer;

import com.example.notificationservice.dto.RentalEventDto;
import com.example.notificationservice.dto.RentalReturnEventDto;
import com.example.notificationservice.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class RentalEventConsumer {

    private final NotificationService notificationService;

    @RabbitListener(queues = "${app.rabbitmq.queues.rental-created}")
    public void handleRentalCreated(RentalEventDto event) {
        log.info("Handling message from rental-created queue for rentalId: {}", event.rentalId());
        notificationService.processRentalCreated(event);
    }

    @RabbitListener(queues = "${app.rabbitmq.queues.rental-returned}")
    public void handleRentalReturned(RentalReturnEventDto event) {
        log.info("Handling message from rental-returned queue for rentalId: {}", event.rentalId());
        notificationService.processRentalReturned(event);
    }
}