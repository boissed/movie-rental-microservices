package com.example.filmservice.controller;

import com.example.filmservice.dto.ActorWithFilmsDTO;
import com.example.filmservice.dto.FilmDTO;
import com.example.filmservice.service.ActorService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/actors")
@RequiredArgsConstructor
public class ActorController {

    private final ActorService actorService;

    // GET /api/actors/{id}/films - Get actor with all their films
    @GetMapping("/{id}/films")
    public ResponseEntity<ActorWithFilmsDTO> getFilmsByActor(@PathVariable Long id) {
        ActorWithFilmsDTO actorWithFilms = actorService.findActorWithFilms(id);
        return ResponseEntity.ok(actorWithFilms);
    }
}