package com.example.notificationservice.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    @Value("${app.rabbitmq.exchange}")
    private String exchangeName;

    @Value("${app.rabbitmq.queues.rental-created}")
    private String rentalCreatedQueueName;

    @Value("${app.rabbitmq.queues.rental-returned}")
    private String rentalReturnedQueueName;

    @Value("${app.rabbitmq.routing-key.rental-created}")
    private String rentalCreatedRoutingKey;

    @Value("${app.rabbitmq.routing-key.rental-returned}")
    private String rentalReturnedRoutingKey;

    @Bean
    public TopicExchange rentalExchange() {
        return new TopicExchange(exchangeName);
    }

    @Bean
    public Queue rentalCreatedQueue() {
        return new Queue(rentalCreatedQueueName, true);
    }

    @Bean
    public Queue rentalReturnedQueue() {
        return new Queue(rentalReturnedQueueName, true);
    }

    @Bean
    public Binding rentalCreatedBinding(Queue rentalCreatedQueue, TopicExchange rentalExchange) {
        return BindingBuilder
                .bind(rentalCreatedQueue)
                .to(rentalExchange)
                .with(rentalCreatedRoutingKey);
    }

    @Bean
    public Binding rentalReturnedBinding(Queue rentalReturnedQueue, TopicExchange rentalExchange) {
        return BindingBuilder
                .bind(rentalReturnedQueue)
                .to(rentalExchange)
                .with(rentalReturnedRoutingKey);
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
