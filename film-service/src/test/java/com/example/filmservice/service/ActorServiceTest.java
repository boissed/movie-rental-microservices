package com.example.filmservice.service;

import com.example.filmservice.dto.ActorWithFilmsDTO;
import com.example.filmservice.dto.FilmDTO;
import com.example.filmservice.exception.ActorNotFoundException;
import com.example.filmservice.repository.ActorRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ActorServiceTest {

    @Mock
    private ActorRepository actorRepository;

    @InjectMocks
    private ActorService actorService;

    // ========== findActorWithFilms Tests ==========

    @Test
    void findActorWithFilms_WithValidId_ReturnsActorWithFilms() {
        // Arrange
        Long actorId = 1L;
        List<FilmDTO> films = List.of(
                new FilmDTO(1L, "ACADEMY DINOSAUR", "Description 1", 2006, 86, new BigDecimal("0.99"), "PG"),
                new FilmDTO(2L, "ACE GOLDFINGER", "Description 2", 2006, 48, new BigDecimal("4.99"), "G")
        );
        ActorWithFilmsDTO expectedActor = new ActorWithFilmsDTO(
                actorId,
                "PENELOPE",
                "GUINESS",
                films
        );
        when(actorRepository.findByIdWithFilms(actorId)).thenReturn(Optional.of(expectedActor));

        // Act
        ActorWithFilmsDTO result = actorService.findActorWithFilms(actorId);

        // Assert
        assertNotNull(result);
        assertEquals(expectedActor.actorId(), result.actorId());
        assertEquals(expectedActor.firstName(), result.firstName());
        assertEquals(expectedActor.lastName(), result.lastName());
        assertEquals(2, result.films().size());
        assertEquals("ACADEMY DINOSAUR", result.films().get(0).title());
        assertEquals("ACE GOLDFINGER", result.films().get(1).title());
        verify(actorRepository).findByIdWithFilms(actorId);
    }

    @Test
    void findActorWithFilms_WithValidIdAndNoFilms_ReturnsActorWithEmptyFilmList() {
        // Arrange
        Long actorId = 1L;
        ActorWithFilmsDTO expectedActor = new ActorWithFilmsDTO(
                actorId,
                "PENELOPE",
                "GUINESS",
                List.of()  // No films
        );
        when(actorRepository.findByIdWithFilms(actorId)).thenReturn(Optional.of(expectedActor));

        // Act
        ActorWithFilmsDTO result = actorService.findActorWithFilms(actorId);

        // Assert
        assertNotNull(result);
        assertEquals(expectedActor.actorId(), result.actorId());
        assertEquals(0, result.films().size());
        verify(actorRepository).findByIdWithFilms(actorId);
    }

    @Test
    void findActorWithFilms_WithNullId_ThrowsIllegalArgumentException() {
        // Act & Assert
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> actorService.findActorWithFilms(null)
        );

        assertEquals("Actor ID must be a positive number", exception.getMessage());
        verify(actorRepository, never()).findByIdWithFilms(any());
    }

    @Test
    void findActorWithFilms_WithZeroId_ThrowsIllegalArgumentException() {
        // Act & Assert
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> actorService.findActorWithFilms(0L)
        );

        assertEquals("Actor ID must be a positive number", exception.getMessage());
        verify(actorRepository, never()).findByIdWithFilms(any());
    }

    @Test
    void findActorWithFilms_WithNegativeId_ThrowsIllegalArgumentException() {
        // Act & Assert
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> actorService.findActorWithFilms(-1L)
        );

        assertEquals("Actor ID must be a positive number", exception.getMessage());
        verify(actorRepository, never()).findByIdWithFilms(any());
    }

    @Test
    void findActorWithFilms_WithNonExistentId_ThrowsActorNotFoundException() {
        // Arrange
        Long actorId = 999L;
        when(actorRepository.findByIdWithFilms(actorId)).thenReturn(Optional.empty());

        // Act & Assert
        ActorNotFoundException exception = assertThrows(
                ActorNotFoundException.class,
                () -> actorService.findActorWithFilms(actorId)
        );

        assertEquals("Actor not found with id: 999", exception.getMessage());
        verify(actorRepository).findByIdWithFilms(actorId);
    }
}