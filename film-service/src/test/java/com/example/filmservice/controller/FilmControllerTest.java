package com.example.filmservice.controller;

import com.example.filmservice.dto.ActorDTO;
import com.example.filmservice.dto.FilmDTO;
import com.example.filmservice.dto.FilmWithActorsDTO;
import com.example.filmservice.dto.PagedResponse;
import com.example.filmservice.exception.FilmNotFoundException;
import com.example.filmservice.service.FilmService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.mockito.ArgumentMatchers.argThat;

@WebMvcTest(FilmController.class)
class FilmControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private FilmService filmService;

    // ========== GET /api/films/{id} Tests ==========

    @Test
    void getFilmById_WithValidId_ReturnsOk() throws Exception {
        // Arrange
        Long filmId = 1L;
        List<ActorDTO> actors = List.of(
                new ActorDTO(1L, "PENELOPE", "GUINESS"),
                new ActorDTO(10L, "CHRISTIAN", "GABLE")
        );
        FilmWithActorsDTO film = new FilmWithActorsDTO(
                filmId,
                "ACADEMY DINOSAUR",
                "A Epic Drama of a Feminist And a Mad Scientist",
                2006,
                86,
                new BigDecimal("0.99"),
                "PG",
                actors
        );
        when(filmService.findById(filmId)).thenReturn(film);

        // Act & Assert
        mockMvc.perform(get("/api/films/{id}", filmId))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.filmId").value(1))
                .andExpect(jsonPath("$.title").value("ACADEMY DINOSAUR"))
                .andExpect(jsonPath("$.description").value("A Epic Drama of a Feminist And a Mad Scientist"))
                .andExpect(jsonPath("$.releaseYear").value(2006))
                .andExpect(jsonPath("$.length").value(86))
                .andExpect(jsonPath("$.rentalRate").value(0.99))
                .andExpect(jsonPath("$.rating").value("PG"))
                .andExpect(jsonPath("$.actors", hasSize(2)))
                .andExpect(jsonPath("$.actors[0].actorId").value(1))
                .andExpect(jsonPath("$.actors[0].firstName").value("PENELOPE"))
                .andExpect(jsonPath("$.actors[0].lastName").value("GUINESS"))
                .andExpect(jsonPath("$.actors[1].actorId").value(10))
                .andExpect(jsonPath("$.actors[1].firstName").value("CHRISTIAN"))
                .andExpect(jsonPath("$.actors[1].lastName").value("GABLE"));

        verify(filmService).findById(filmId);
    }

    @Test
    void getFilmById_WithValidIdAndNoActors_ReturnsOk() throws Exception {
        // Arrange
        Long filmId = 1L;
        FilmWithActorsDTO film = new FilmWithActorsDTO(
                filmId,
                "ACADEMY DINOSAUR",
                "A Epic Drama of a Feminist And a Mad Scientist",
                2006,
                86,
                new BigDecimal("0.99"),
                "PG",
                List.of()  // No actors
        );
        when(filmService.findById(filmId)).thenReturn(film);

        // Act & Assert
        mockMvc.perform(get("/api/films/{id}", filmId))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.filmId").value(1))
                .andExpect(jsonPath("$.title").value("ACADEMY DINOSAUR"))
                .andExpect(jsonPath("$.actors", hasSize(0)));

        verify(filmService).findById(filmId);
    }

    @Test
    void getFilmById_WithNonExistentId_ReturnsNotFound() throws Exception {
        // Arrange
        Long filmId = 999L;
        when(filmService.findById(filmId))
                .thenThrow(new FilmNotFoundException("Film not found with id: " + filmId));

        // Act & Assert
        mockMvc.perform(get("/api/films/{id}", filmId))
                .andExpect(status().isNotFound());

        verify(filmService).findById(filmId);
    }

    @Test
    void getFilmById_WithInvalidId_ReturnsBadRequest() throws Exception {
        // Arrange
        Long filmId = -1L;
        when(filmService.findById(filmId))
                .thenThrow(new IllegalArgumentException("Film ID must be a positive number"));

        // Act & Assert
        mockMvc.perform(get("/api/films/{id}", filmId))
                .andExpect(status().isBadRequest());

        verify(filmService).findById(filmId);
    }

    // ========== GET /api/films Tests ==========

    @Test
    void getAllFilms_WithDefaultParameters_ReturnsPagedResponse() throws Exception {
        // Arrange
        List<FilmDTO> films = List.of(
                new FilmDTO(1L, "Film 1", "Description 1", 2006, 86, new BigDecimal("0.99"), "PG"),
                new FilmDTO(2L, "Film 2", "Description 2", 2007, 90, new BigDecimal("2.99"), "PG-13")
        );
        PagedResponse<FilmDTO> pagedResponse = new PagedResponse<>(
                films,
                new PagedResponse.PaginationMetadata(1, 20, 100L, 5)  // page, size, total, totalPages
        );

        when(filmService.findAll(any(Pageable.class))).thenReturn(pagedResponse);

        // Act & Assert
        mockMvc.perform(get("/api/films"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[0].filmId").value(1))
                .andExpect(jsonPath("$.data[0].title").value("Film 1"))
                .andExpect(jsonPath("$.data[1].filmId").value(2))
                .andExpect(jsonPath("$.data[1].title").value("Film 2"))
                .andExpect(jsonPath("$.pagination.page").value(1))
                .andExpect(jsonPath("$.pagination.size").value(20))
                .andExpect(jsonPath("$.pagination.total").value(100))
                .andExpect(jsonPath("$.pagination.totalPages").value(5));

        // Verify the Pageable has correct default sort
        verify(filmService).findAll(argThat(pageable -> {
            Sort.Order order = pageable.getSort().getOrderFor("filmId");
            return pageable.getPageNumber() == 0 &&
                    pageable.getPageSize() == 20 &&
                    order != null &&
                    order.getDirection() == Sort.Direction.ASC;
        }));
    }

    @Test
    void getAllFilms_WithCustomParameters_ReturnsPagedResponse() throws Exception {
        // Arrange
        List<FilmDTO> films = List.of(
                new FilmDTO(11L, "Film 11", "Description", 2006, 86, new BigDecimal("0.99"), "PG")
        );
        PagedResponse<FilmDTO> pagedResponse = new PagedResponse<>(
                films,
                new PagedResponse.PaginationMetadata(2, 5, 100L, 20)  // page, size, total, totalPages
        );

        when(filmService.findAll(any(Pageable.class))).thenReturn(pagedResponse);

        // Act & Assert
        mockMvc.perform(get("/api/films")
                        .param("page", "2")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.pagination.page").value(2))
                .andExpect(jsonPath("$.pagination.size").value(5))
                .andExpect(jsonPath("$.pagination.totalPages").value(20));

        verify(filmService).findAll(any(Pageable.class));
    }


    @Test
    void getAllFilms_WithEmptyResult_ReturnsEmptyPagedResponse() throws Exception {
        // Arrange
        PagedResponse<FilmDTO> pagedResponse = new PagedResponse<>(
                List.of(),
                new PagedResponse.PaginationMetadata(1, 20, 0L, 0)  // page, size, total, totalPages
        );

        when(filmService.findAll(any(Pageable.class))).thenReturn(pagedResponse);

        // Act & Assert
        mockMvc.perform(get("/api/films"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(0)))
                .andExpect(jsonPath("$.pagination.total").value(0));

        verify(filmService).findAll(any(Pageable.class));
    }

    @Test
    void getAllFilms_WithInvalidPage_ReturnsBadRequest() throws Exception {
        // Arrange
        when(filmService.findAll(any(Pageable.class)))
                .thenThrow(new IllegalArgumentException("Page must be greater than 0"));

        // Act & Assert
        mockMvc.perform(get("/api/films")
                        .param("page", "0"))
                .andExpect(status().isBadRequest());

        verify(filmService).findAll(any(Pageable.class));
    }

    @Test
    void getAllFilms_WithInvalidSize_ReturnsBadRequest() throws Exception {
        // Arrange
        when(filmService.findAll(any(Pageable.class)))
                .thenThrow(new IllegalArgumentException("Size must be at least 1"));

        // Act & Assert
        mockMvc.perform(get("/api/films")
                        .param("size", "0"))
                .andExpect(status().isBadRequest());

        verify(filmService).findAll(any(Pageable.class));
    }

    // ========== GET /api/films/search Tests ==========

    @Test
    void searchFilms_WithValidTitle_ReturnsFilms() throws Exception {
        // Arrange
        String searchTitle = "ACADEMY";
        List<FilmDTO> films = List.of(
                new FilmDTO(1L, "ACADEMY DINOSAUR", "Description", 2006, 86, new BigDecimal("0.99"), "PG"),
                new FilmDTO(2L, "ACADEMY ANGELS", "Description", 2007, 90, new BigDecimal("2.99"), "PG-13")
        );

        when(filmService.searchByTitle(searchTitle)).thenReturn(films);

        // Act & Assert
        mockMvc.perform(get("/api/films/search")
                        .param("title", searchTitle))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].title").value("ACADEMY DINOSAUR"))
                .andExpect(jsonPath("$[1].title").value("ACADEMY ANGELS"));

        verify(filmService).searchByTitle(searchTitle);
    }

    @Test
    void searchFilms_WithNoMatches_ReturnsEmptyList() throws Exception {
        // Arrange
        String searchTitle = "NONEXISTENT";
        when(filmService.searchByTitle(searchTitle)).thenReturn(List.of());

        // Act & Assert
        mockMvc.perform(get("/api/films/search")
                        .param("title", searchTitle))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        verify(filmService).searchByTitle(searchTitle);
    }

    @Test
    void searchFilms_WithMissingTitleParameter_ReturnsBadRequest() throws Exception {
        // Act & Assert
        mockMvc.perform(get("/api/films/search"))
                .andExpect(status().isBadRequest());

        verify(filmService, never()).searchByTitle(any());
    }

    @Test
    void searchFilms_WithEmptyTitle_ReturnsBadRequest() throws Exception {
        // Arrange
        when(filmService.searchByTitle(""))
                .thenThrow(new IllegalArgumentException("Search title cannot be null or empty"));

        // Act & Assert
        mockMvc.perform(get("/api/films/search")
                        .param("title", ""))
                .andExpect(status().isBadRequest());

        verify(filmService).searchByTitle("");
    }
}