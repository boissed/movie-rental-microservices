package com.example.rentalservice.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class RentalEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    @Value("${app.rabbitmq.exchange:rental-events}")
    private String exchange;

    @Value("${app.rabbitmq.routing-key.rental-created:rental.created}")
    private String rentalCreatedRoutingKey;

    @Value("${app.rabbitmq.routing-key.rental-returned:rental.returned}")
    private String rentalReturnedRoutingKey;

    /**
     * Listens for RentalEventDto and publishes to RabbitMQ ONLY AFTER the DB transaction commits successfully.
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onRentalCreated(RentalEventDto event) {
        log.info("DB transaction committed. Publishing rental created event for rentalId: {} to exchange: {}",
                event.rentalId(), exchange);
        try {
            rabbitTemplate.convertAndSend(exchange, rentalCreatedRoutingKey, event);
        } catch (Exception ex) {
            log.error("Failed to publish rental.created event to RabbitMQ for rentalId: {}. Error: {}",
                    event.rentalId(), ex.getMessage());
            // Since DB is already committed, log error or send to a dead-letter/retry queue
        }
    }

    /**
     * Listens for RentalReturnEventDto and publishes to RabbitMQ ONLY AFTER the DB transaction commits successfully.
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onRentalReturned(RentalReturnEventDto event) {
        log.info("DB transaction committed. Publishing rental returned event for rentalId: {} to exchange: {}",
                event.rentalId(), exchange);
        try {
            rabbitTemplate.convertAndSend(exchange, rentalReturnedRoutingKey, event);
        } catch (Exception ex) {
            log.error("Failed to publish rental.returned event to RabbitMQ for rentalId: {}. Error: {}",
                    event.rentalId(), ex.getMessage());
        }
    }
}