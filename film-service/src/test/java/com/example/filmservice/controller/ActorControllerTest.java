package com.example.filmservice.controller;

import com.example.filmservice.dto.ActorWithFilmsDTO;
import com.example.filmservice.dto.FilmDTO;
import com.example.filmservice.exception.ActorNotFoundException;
import com.example.filmservice.service.ActorService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ActorController.class)
class ActorControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ActorService actorService;

    // ========== GET /api/actors/{id}/films Tests ==========

    @Test
    void getFilmsByActor_WithValidId_ReturnsActorWithFilms() throws Exception {
        // Arrange
        Long actorId = 1L;
        List<FilmDTO> films = List.of(
                new FilmDTO(1L, "ACADEMY DINOSAUR", "Description 1", 2006, 86, new BigDecimal("0.99"), "PG"),
                new FilmDTO(2L, "ACE GOLDFINGER", "Description 2", 2006, 48, new BigDecimal("4.99"), "G")
        );
        ActorWithFilmsDTO actorWithFilms = new ActorWithFilmsDTO(
                actorId,
                "PENELOPE",
                "GUINESS",
                films
        );
        when(actorService.findActorWithFilms(actorId)).thenReturn(actorWithFilms);

        // Act & Assert
        mockMvc.perform(get("/api/actors/{id}/films", actorId))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.actorId").value(1))
                .andExpect(jsonPath("$.firstName").value("PENELOPE"))
                .andExpect(jsonPath("$.lastName").value("GUINESS"))
                .andExpect(jsonPath("$.films", hasSize(2)))
                .andExpect(jsonPath("$.films[0].filmId").value(1))
                .andExpect(jsonPath("$.films[0].title").value("ACADEMY DINOSAUR"))
                .andExpect(jsonPath("$.films[1].filmId").value(2))
                .andExpect(jsonPath("$.films[1].title").value("ACE GOLDFINGER"));

        verify(actorService).findActorWithFilms(actorId);
    }

    @Test
    void getFilmsByActor_WithValidIdAndNoFilms_ReturnsActorWithEmptyFilmList() throws Exception {
        // Arrange
        Long actorId = 1L;
        ActorWithFilmsDTO actorWithFilms = new ActorWithFilmsDTO(
                actorId,
                "PENELOPE",
                "GUINESS",
                List.of()  // No films
        );
        when(actorService.findActorWithFilms(actorId)).thenReturn(actorWithFilms);

        // Act & Assert
        mockMvc.perform(get("/api/actors/{id}/films", actorId))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.actorId").value(1))
                .andExpect(jsonPath("$.firstName").value("PENELOPE"))
                .andExpect(jsonPath("$.lastName").value("GUINESS"))
                .andExpect(jsonPath("$.films", hasSize(0)));

        verify(actorService).findActorWithFilms(actorId);
    }

    @Test
    void getFilmsByActor_WithNonExistentId_ReturnsNotFound() throws Exception {
        // Arrange
        Long actorId = 999L;
        when(actorService.findActorWithFilms(actorId))
                .thenThrow(new ActorNotFoundException(actorId));

        // Act & Assert
        mockMvc.perform(get("/api/actors/{id}/films", actorId))
                .andExpect(status().isNotFound());

        verify(actorService).findActorWithFilms(actorId);
    }

    @Test
    void getFilmsByActor_WithInvalidId_ReturnsBadRequest() throws Exception {
        // Arrange
        Long actorId = -1L;
        when(actorService.findActorWithFilms(actorId))
                .thenThrow(new IllegalArgumentException("Actor ID must be a positive number"));

        // Act & Assert
        mockMvc.perform(get("/api/actors/{id}/films", actorId))
                .andExpect(status().isBadRequest());

        verify(actorService).findActorWithFilms(actorId);
    }
}
