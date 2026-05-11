
package com.example.filmservice.dto;

import java.math.BigDecimal;

public record FilmDTO(
        Long filmId,
        String title,
        String description,
        Integer releaseYear,
        Integer length,
        BigDecimal rentalRate,
        String rating
) {}