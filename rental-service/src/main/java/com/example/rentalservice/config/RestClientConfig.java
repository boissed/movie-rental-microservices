package com.example.rentalservice.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class RestClientConfig {

    @Value("${app.services.film-service.url:http://localhost:8081}")
    private String filmServiceUrl;

    @Value("${app.services.customer-service.url:http://localhost:8083}")
    private String customerServiceUrl;

    /**
     * Pre-configured RestClient bean for film-service.
     */
    @Bean
    public RestClient filmServiceClient(RestClient.Builder builder) {
        return builder
                .baseUrl(filmServiceUrl)
                .build();
    }

    /**
     * Pre-configured RestClient bean for customer-service.
     */
    @Bean
    public RestClient customerServiceClient(RestClient.Builder builder) {
        return builder
                .baseUrl(customerServiceUrl)
                .build();
    }
}