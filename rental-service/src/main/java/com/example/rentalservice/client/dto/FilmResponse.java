package com.example.rentalservice.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;

@JsonIgnoreProperties(ignoreUnknown = true)
public record FilmResponse(
        Long filmId,
        String title,
        String description,
        Integer releaseYear,
        Integer length,
        BigDecimal rentalRate,
        String rating
) {}