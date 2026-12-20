package com.example.rentalservice.client;

import com.example.rentalservice.client.dto.FilmResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.util.Optional;

@Slf4j
@Component
public class FilmClient {

    private final RestClient filmServiceClient;

    public FilmClient(@Qualifier("filmServiceClient") RestClient filmServiceClient) {
        this.filmServiceClient = filmServiceClient;
    }

    /**
     * Calls film-service: GET /api/films/{filmId}
     *
     * @param filmId the film identifier
     * @return Optional containing the film details, or empty Optional on 404 / client error
     */
    public Optional<FilmResponse> getFilmById(Integer filmId) {
        if (filmId == null || filmId <= 0) {
            return Optional.empty();
        }

        try {
            FilmResponse response = filmServiceClient.get()
                    .uri("/api/films/{filmId}", filmId)
                    .retrieve()
                    .onStatus(HttpStatusCode::is4xxClientError, (request, clientResponse) -> {
                        if (clientResponse.getStatusCode().value() == 404) {
                            log.info("Film not found in film-service for filmId: {}", filmId);
                        } else {
                            log.warn("Client error ({}) calling film-service for filmId: {}",
                                    clientResponse.getStatusCode(), filmId);
                        }
                    })
                    .body(FilmResponse.class);

            return Optional.ofNullable(response);
        } catch (HttpClientErrorException.NotFound ex) {
            log.info("Film with ID {} not found in film-service, returning empty", filmId);
            return Optional.empty();
        } catch (Exception ex) {
            log.error("Failed to fetch film from film-service for filmId: {}. Error: {}",
                    filmId, ex.getMessage());
            // Return empty so that rental history still renders even if film-service is temporarily unavailable
            return Optional.empty();
        }
    }
}