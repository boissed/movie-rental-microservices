package com.example.filmservice.dto;

import java.util.List;

public record ActorWithFilmsDTO(
        Long actorId,
        String firstName,
        String lastName,
        List<FilmDTO> films
) {}
