package com.example.filmservice.controller;

import com.example.filmservice.dto.FilmDTO;
import com.example.filmservice.dto.FilmWithActorsDTO;
import com.example.filmservice.dto.PagedResponse;
import com.example.filmservice.service.FilmService;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/films")
@RequiredArgsConstructor
public class FilmController {

    private final FilmService filmService;

    // GET /api/films/{id} - Get single film with actors
    @GetMapping("/{id}")
    public ResponseEntity<FilmWithActorsDTO> getFilmById(@PathVariable Long id) {
        FilmWithActorsDTO film = filmService.findById(id);
        return ResponseEntity.ok(film);
    }

    // GET /api/films?page=1&size=20&sort=title,asc - List all films with pagination (1-based)
    @GetMapping
    public ResponseEntity<PagedResponse<FilmDTO>> getAllFilms(@ParameterObject Pageable pageable) {
        PagedResponse<FilmDTO> response = filmService.findAll(pageable);
        return ResponseEntity.ok(response);
    }

    // GET /api/films/search?title=ACADEMY - Search by title
    @GetMapping("/search")
    public ResponseEntity<List<FilmDTO>> searchFilms(@RequestParam String title) {
        List<FilmDTO> films = filmService.searchByTitle(title);
        return ResponseEntity.ok(films);
    }
}