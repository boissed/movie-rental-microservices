package com.example.filmservice.dto;

import java.math.BigDecimal;
import java.util.List;

public record FilmWithActorsDTO(
        Long filmId,
        String title,
        String description,
        Integer releaseYear,
        Integer length,
        BigDecimal rentalRate,
        String rating,
        List<ActorDTO> actors
) {}
