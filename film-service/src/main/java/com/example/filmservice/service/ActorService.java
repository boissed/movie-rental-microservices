package com.example.filmservice.service;

import com.example.filmservice.dto.ActorWithFilmsDTO;
import com.example.filmservice.exception.ActorNotFoundException;
import com.example.filmservice.repository.ActorRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ActorService {

    private final ActorRepository actorRepository;

    public ActorWithFilmsDTO findActorWithFilms(Long actorId) {
        if (actorId == null || actorId <= 0) {
            throw new IllegalArgumentException("Actor ID must be a positive number");
        }

        return actorRepository.findByIdWithFilms(actorId)
                .orElseThrow(() -> new ActorNotFoundException(actorId));
    }
}