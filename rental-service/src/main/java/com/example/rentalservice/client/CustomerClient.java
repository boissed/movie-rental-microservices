package com.example.rentalservice.client;

import com.example.rentalservice.client.dto.CustomerResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.util.Optional;

@Slf4j
@Component
public class CustomerClient {

    private final RestClient customerServiceClient;

    public CustomerClient(@Qualifier("customerServiceClient") RestClient customerServiceClient) {
        this.customerServiceClient = customerServiceClient;
    }

    /**
     * Calls customer-service: GET /api/customers/{customerId}
     *
     * @param customerId the customer identifier
     * @return Optional containing the customer details, or empty Optional on 404 / client error
     */
    public Optional<CustomerResponse> getCustomerById(Long customerId) {
        if (customerId == null || customerId <= 0) {
            return Optional.empty();
        }

        try {
            CustomerResponse response = customerServiceClient.get()
                    .uri("/api/customers/{customerId}", customerId)
                    .retrieve()
                    .onStatus(HttpStatusCode::is4xxClientError, (request, clientResponse) -> {
                        if (clientResponse.getStatusCode().value() == 404) {
                            log.info("Customer not found in customer-service for customerId: {}", customerId);
                        } else {
                            log.warn("Client error ({}) calling customer-service for customerId: {}",
                                    clientResponse.getStatusCode(), customerId);
                        }
                    })
                    .body(CustomerResponse.class);

            return Optional.ofNullable(response);
        } catch (HttpClientErrorException.NotFound ex) {
            log.info("Customer with ID {} not found in customer-service, returning empty", customerId);
            return Optional.empty();
        } catch (Exception ex) {
            log.error("Failed to fetch customer from customer-service for customerId: {}. Error: {}",
                    customerId, ex.getMessage());
            // Return empty so rental/return operations continue smoothly without throwing exceptions
            return Optional.empty();
        }
    }
}