package com.example.customerservice.client;

import com.example.customerservice.client.dto.PagedRentalResponse;
import com.example.customerservice.client.dto.RentalItemResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.util.Collections;
import java.util.List;

@Slf4j
@Component
public class RentalClient {

    private final RestClient rentalServiceClient;

    public RentalClient(@Qualifier("rentalServiceClient") RestClient rentalServiceClient) {
        this.rentalServiceClient = rentalServiceClient;
    }

    /**
     * Calls rental-service: GET /api/rentals/customer/{customerId}
     *
     * @param customerId the customer identifier
     * @return list of rentals for the customer, or empty list if none found / on 404
     */
    public List<RentalItemResponse> getRentalsByCustomerId(Integer customerId) {
        try {
            PagedRentalResponse response = rentalServiceClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/api/rentals/customer/{customerId}")
                            .queryParam("size", 100)
                            .build(customerId))
                    .retrieve()
                    .onStatus(HttpStatusCode::is4xxClientError, (request, clientResponse) -> {
                        if (clientResponse.getStatusCode().value() == 404) {
                            log.info("No rentals found in rental-service for customerId: {}", customerId);
                        } else {
                            log.warn("Client error ({}) calling rental-service for customerId: {}",
                                    clientResponse.getStatusCode(), customerId);
                        }
                    })
                    .body(PagedRentalResponse.class);

            return response != null && response.data() != null ? response.data() : Collections.emptyList();
        } catch (HttpClientErrorException.NotFound ex) {
            log.info("Customer {} not found in rental-service, returning empty rentals", customerId);
            return Collections.emptyList();
        } catch (Exception ex) {
            log.error("Failed to fetch rentals from rental-service for customerId: {}. Error: {}",
                    customerId, ex.getMessage());
            throw new RuntimeException("Unable to retrieve rental information at this time", ex);
        }
    }
}