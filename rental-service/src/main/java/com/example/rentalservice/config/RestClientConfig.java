package com.example.rentalservice.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class RestClientConfig {

    @Value("${app.services.film-service.url:http://localhost:8081}")
    private String filmServiceUrl;

    /**
     * Pre-configured RestClient bean for film-service.
     *
     * Injected RestClient.Builder defaults provided by Spring Boot AutoConfiguration:
     * - Request Factory: SimpleClientHttpRequestFactory (java.net.HttpURLConnection)
     * - Message Converters: Pre-registered Jackson converters (ObjectMapper for JSON), String, and Byte converters
     * - Default Headers: Accept: application/json
     * - Error Handling: Default response status handler (throws HttpClientErrorException for 4xx, HttpServerErrorException for 5xx)
     * - Timeouts: System/JVM default (can be overridden via ClientHttpRequestFactory if needed)
     */
    @Bean
    public RestClient filmServiceClient(RestClient.Builder builder) {
        return builder
                .baseUrl(filmServiceUrl)
                .build();
    }
}