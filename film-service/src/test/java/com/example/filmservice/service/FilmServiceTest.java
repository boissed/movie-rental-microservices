package com.example.filmservice.service;

import com.example.filmservice.config.PaginationConfig;
import com.example.filmservice.dto.ActorDTO;
import com.example.filmservice.dto.FilmDTO;
import com.example.filmservice.dto.FilmWithActorsDTO;
import com.example.filmservice.dto.PagedResponse;
import com.example.filmservice.exception.FilmNotFoundException;
import com.example.filmservice.repository.FilmRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FilmServiceTest {

    @Mock
    private FilmRepository filmRepository;

    @Mock
    private PaginationConfig paginationConfig;

    @InjectMocks
    private FilmService filmService;

    // ========== findById Tests ==========

    @Test
    void findById_WithValidId_ReturnsFilm() {
        // Arrange
        Long filmId = 1L;
        List<ActorDTO> actors = List.of(
                new ActorDTO(1L, "PENELOPE", "GUINESS"),
                new ActorDTO(10L, "CHRISTIAN", "GABLE")
        );
        FilmWithActorsDTO expectedFilm = new FilmWithActorsDTO(
                filmId,
                "ACADEMY DINOSAUR",
                "A Epic Drama of a Feminist And a Mad Scientist",
                2006,
                86,
                new BigDecimal("0.99"),
                "PG",
                actors
        );
        when(filmRepository.findByIdWithActors(filmId)).thenReturn(Optional.of(expectedFilm));

        // Act
        FilmWithActorsDTO result = filmService.findById(filmId);

        // Assert
        assertNotNull(result);
        assertEquals(expectedFilm.filmId(), result.filmId());
        assertEquals(expectedFilm.title(), result.title());
        assertEquals(2, result.actors().size());
        assertEquals("PENELOPE", result.actors().get(0).firstName());
        assertEquals("GUINESS", result.actors().get(0).lastName());
        verify(filmRepository).findByIdWithActors(filmId);
    }

    @Test
    void findById_WithValidIdAndNoActors_ReturnsFilmWithEmptyActorList() {
        // Arrange
        Long filmId = 1L;
        FilmWithActorsDTO expectedFilm = new FilmWithActorsDTO(
                filmId,
                "ACADEMY DINOSAUR",
                "A Epic Drama of a Feminist And a Mad Scientist",
                2006,
                86,
                new BigDecimal("0.99"),
                "PG",
                List.of()  // No actors
        );
        when(filmRepository.findByIdWithActors(filmId)).thenReturn(Optional.of(expectedFilm));

        // Act
        FilmWithActorsDTO result = filmService.findById(filmId);

        // Assert
        assertNotNull(result);
        assertEquals(expectedFilm.filmId(), result.filmId());
        assertEquals(0, result.actors().size());
        verify(filmRepository).findByIdWithActors(filmId);
    }

    @Test
    void findById_WithNullId_ThrowsIllegalArgumentException() {
        // Act & Assert
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> filmService.findById(null)
        );

        assertEquals("Film ID must be a positive number", exception.getMessage());
        verify(filmRepository, never()).findByIdWithActors(any());
    }

    @Test
    void findById_WithZeroId_ThrowsIllegalArgumentException() {
        // Act & Assert
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> filmService.findById(0L)
        );

        assertEquals("Film ID must be a positive number", exception.getMessage());
        verify(filmRepository, never()).findByIdWithActors(any());
    }

    @Test
    void findById_WithNegativeId_ThrowsIllegalArgumentException() {
        // Act & Assert
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> filmService.findById(-1L)
        );

        assertEquals("Film ID must be a positive number", exception.getMessage());
        verify(filmRepository, never()).findByIdWithActors(any());
    }

    @Test
    void findById_WithNonExistentId_ThrowsFilmNotFoundException() {
        // Arrange
        Long filmId = 999L;
        when(filmRepository.findByIdWithActors(filmId)).thenReturn(Optional.empty());

        // Act & Assert
        FilmNotFoundException exception = assertThrows(
                FilmNotFoundException.class,
                () -> filmService.findById(filmId)
        );

        assertEquals("Film not found with id: 999", exception.getMessage());
        verify(filmRepository).findByIdWithActors(filmId);
    }

    // ========== findAll Tests ==========

    @Test
    void findAll_WithValidParameters_ReturnsPagedResponse() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 20, Sort.by("filmId").ascending());
        long totalCount = 100L;

        List<FilmDTO> films = List.of(
                new FilmDTO(1L, "Film 1", "Description 1", 2006, 86, new BigDecimal("0.99"), "PG"),
                new FilmDTO(2L, "Film 2", "Description 2", 2007, 90, new BigDecimal("2.99"), "PG-13")
        );

        when(paginationConfig.getMinPageSize()).thenReturn(1);
        when(paginationConfig.getMaxPageSize()).thenReturn(100);
        when(filmRepository.findAll(0, 20, pageable.getSort())).thenReturn(films);
        when(filmRepository.count()).thenReturn(totalCount);

        // Act
        PagedResponse<FilmDTO> result = filmService.findAll(pageable);

        // Assert
        assertNotNull(result);
        assertEquals(2, result.data().size());
        assertEquals(1, result.pagination().page());  // 1-based page
        assertEquals(20, result.pagination().size());
        assertEquals(totalCount, result.pagination().total());
        assertEquals(5, result.pagination().totalPages());  // 100 / 20 = 5
        verify(filmRepository).findAll(0, 20, pageable.getSort());
        verify(filmRepository).count();
    }

    @Test
    void findAll_WithEmptyResult_ReturnsEmptyPagedResponse() {
        // Arrange
        Pageable pageable = PageRequest.of(50, 20, Sort.by("filmId").ascending());
        long totalCount = 100L;

        when(paginationConfig.getMinPageSize()).thenReturn(1);
        when(paginationConfig.getMaxPageSize()).thenReturn(100);
        when(filmRepository.findAll(1000, 20, pageable.getSort())).thenReturn(List.of());
        when(filmRepository.count()).thenReturn(totalCount);

        // Act
        PagedResponse<FilmDTO> result = filmService.findAll(pageable);

        // Assert
        assertNotNull(result);
        assertTrue(result.data().isEmpty());
        assertEquals(totalCount, result.pagination().total());
    }
    @Test
    void findAll_WithSizeBelowMin_ThrowsIllegalArgumentException() {
        // Arrange
        Pageable pageable = mock(Pageable.class);
        when(pageable.getPageNumber()).thenReturn(0);
        when(pageable.getPageSize()).thenReturn(0);  // Invalid size

        when(paginationConfig.getMinPageSize()).thenReturn(1);
        // Removed: when(paginationConfig.getMaxPageSize()).thenReturn(100);
        // This stubbing is unnecessary because the validation fails before reaching maxPageSize check

        // Act & Assert
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> filmService.findAll(pageable)
        );

        assertTrue(exception.getMessage().contains("Size must be at least"));
        verify(filmRepository, never()).findAll(anyInt(), anyInt(), any(Sort.class));
    }

    @Test
    void findAll_WithSizeAboveMax_ThrowsIllegalArgumentException() {
        // Arrange
        Pageable pageable = mock(Pageable.class);
        when(pageable.getPageNumber()).thenReturn(0);
        when(pageable.getPageSize()).thenReturn(200);  // Size above max

        when(paginationConfig.getMinPageSize()).thenReturn(1);
        when(paginationConfig.getMaxPageSize()).thenReturn(100);

        // Act & Assert
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> filmService.findAll(pageable)
        );

        assertTrue(exception.getMessage().contains("Size must not exceed"));
        verify(filmRepository, never()).findAll(anyInt(), anyInt(), any(Sort.class));
    }

    // ========== searchByTitle Tests ==========

    @Test
    void searchByTitle_WithValidTitle_ReturnsFilms() {
        // Arrange
        String searchTitle = "ACADEMY";
        List<FilmDTO> expectedFilms = List.of(
                new FilmDTO(1L, "ACADEMY DINOSAUR", "Description", 2006, 86, new BigDecimal("0.99"), "PG")
        );

        when(filmRepository.searchByTitle(searchTitle)).thenReturn(expectedFilms);

        // Act
        List<FilmDTO> result = filmService.searchByTitle(searchTitle);

        // Assert
        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals("ACADEMY DINOSAUR", result.get(0).title());
        verify(filmRepository).searchByTitle(searchTitle);
    }

    @Test
    void searchByTitle_WithTitleHavingWhitespace_TrimsAndSearches() {
        // Arrange
        String searchTitle = "  ACADEMY  ";
        String trimmedTitle = "ACADEMY";
        List<FilmDTO> expectedFilms = List.of(
                new FilmDTO(1L, "ACADEMY DINOSAUR", "Description", 2006, 86, new BigDecimal("0.99"), "PG")
        );

        when(filmRepository.searchByTitle(trimmedTitle)).thenReturn(expectedFilms);

        // Act
        List<FilmDTO> result = filmService.searchByTitle(searchTitle);

        // Assert
        assertNotNull(result);
        assertEquals(1, result.size());
        verify(filmRepository).searchByTitle(trimmedTitle);
    }

    @Test
    void searchByTitle_WithNoMatches_ReturnsEmptyList() {
        // Arrange
        String searchTitle = "NONEXISTENT";
        when(filmRepository.searchByTitle(searchTitle)).thenReturn(List.of());

        // Act
        List<FilmDTO> result = filmService.searchByTitle(searchTitle);

        // Assert
        assertNotNull(result);
        assertTrue(result.isEmpty());
        verify(filmRepository).searchByTitle(searchTitle);
    }

    @Test
    void searchByTitle_WithNullTitle_ThrowsIllegalArgumentException() {
        // Act & Assert
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> filmService.searchByTitle(null)
        );

        assertEquals("Search title cannot be null or empty", exception.getMessage());
        verify(filmRepository, never()).searchByTitle(any());
    }

    @Test
    void searchByTitle_WithEmptyTitle_ThrowsIllegalArgumentException() {
        // Act & Assert
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> filmService.searchByTitle("")
        );

        assertEquals("Search title cannot be null or empty", exception.getMessage());
        verify(filmRepository, never()).searchByTitle(any());
    }

    @Test
    void searchByTitle_WithBlankTitle_ThrowsIllegalArgumentException() {
        // Act & Assert
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> filmService.searchByTitle("   ")
        );

        assertEquals("Search title cannot be null or empty", exception.getMessage());
        verify(filmRepository, never()).searchByTitle(any());
    }

    @Test
    void findAll_WithPage2Size10_CalculatesCorrectOffsetAndReturnsPagedResponse() {
        // Arrange
        Pageable pageable = PageRequest.of(2, 10, Sort.by("title").descending());

        // Calculate expected offset and limit (mimicking what the service does)
        int expectedOffset = pageable.getPageNumber() * pageable.getPageSize();  // 2 * 10 = 20
        int expectedLimit = pageable.getPageSize();  // 10
        long totalCount = 100L;

        List<FilmDTO> films = List.of(
                new FilmDTO(21L, "Film 21", "Description 21", 2006, 86, new BigDecimal("0.99"), "PG"),
                new FilmDTO(22L, "Film 22", "Description 22", 2007, 90, new BigDecimal("2.99"), "PG-13"),
                new FilmDTO(23L, "Film 23", "Description 23", 2008, 95, new BigDecimal("4.99"), "R")
        );

        when(paginationConfig.getMinPageSize()).thenReturn(1);
        when(paginationConfig.getMaxPageSize()).thenReturn(100);
        when(filmRepository.findAll(expectedOffset, expectedLimit, pageable.getSort()))
                .thenReturn(films);
        when(filmRepository.count()).thenReturn(totalCount);

        // Act
        PagedResponse<FilmDTO> result = filmService.findAll(pageable);

        // Assert
        assertNotNull(result);
        assertEquals(3, result.data().size());
        assertEquals(3, result.pagination().page());  // 1-based page (2 + 1 = 3)
        assertEquals(10, result.pagination().size());
        assertEquals(totalCount, result.pagination().total());
        assertEquals(10, result.pagination().totalPages());  // 100 / 10 = 10

        // Verify correct transformation: page 2, size 10 → offset 20, limit 10
        verify(filmRepository).findAll(20, 10, pageable.getSort());
        verify(filmRepository).count();
    }
}