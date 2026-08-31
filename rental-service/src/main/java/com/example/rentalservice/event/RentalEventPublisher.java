package com.example.rentalservice.event;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class RentalEventPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final String exchange;
    private final String rentalCreatedRoutingKey;
    private final String rentalReturnedRoutingKey;

    public RentalEventPublisher(
            RabbitTemplate rabbitTemplate,
            @Value("${app.rabbitmq.exchange}") String exchange,
            @Value("${app.rabbitmq.routing-key.rental-created}") String rentalCreatedRoutingKey,
            @Value("${app.rabbitmq.routing-key.rental-returned}") String rentalReturnedRoutingKey) {
        this.rabbitTemplate = rabbitTemplate;
        this.exchange = exchange;
        this.rentalCreatedRoutingKey = rentalCreatedRoutingKey;
        this.rentalReturnedRoutingKey = rentalReturnedRoutingKey;
    }

    /**
     * Publishes an event when a new rental is created.
     */
    public void publishRentalCreated(RentalEventDto event) {
        log.info("Publishing rental created event for rentalId: {} to exchange: {} with routingKey: {}",
                event.rentalId(), exchange, rentalCreatedRoutingKey);
        rabbitTemplate.convertAndSend(exchange, rentalCreatedRoutingKey, event);
    }

    /**
     * Publishes an event when a rental is returned.
     */
    public void publishRentalReturned(RentalReturnEventDto event) {
        log.info("Publishing rental returned event for rentalId: {} to exchange: {} with routingKey: {}",
                event.rentalId(), exchange, rentalReturnedRoutingKey);
        rabbitTemplate.convertAndSend(exchange, rentalReturnedRoutingKey, event);
    }
}
