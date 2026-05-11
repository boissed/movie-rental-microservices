package com.example.filmservice.repository;

import com.example.filmservice.dto.ActorWithFilmsDTO;
import com.example.filmservice.dto.FilmDTO;
import com.example.filmservice.jooq.tables.Actor;
import com.example.filmservice.jooq.tables.Film;
import com.example.filmservice.jooq.tables.FilmActor;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.jooq.types.UInteger;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class ActorRepository {

    private final DSLContext dsl;

    private static final Actor ACTOR = Actor.ACTOR;
    private static final Film FILM = Film.FILM;
    private static final FilmActor FILM_ACTOR = FilmActor.FILM_ACTOR;

    public boolean existsById(Long actorId) {
        return dsl.fetchExists(
                dsl.selectOne()
                        .from(ACTOR)
                        .where(ACTOR.ACTOR_ID.eq(UInteger.valueOf(actorId)))
        );
    }

    public Optional<ActorWithFilmsDTO> findByIdWithFilms(Long actorId) {
        // First, get the actor
        var actorRecord = dsl.selectFrom(ACTOR)
                .where(ACTOR.ACTOR_ID.eq(UInteger.valueOf(actorId)))
                .fetchOne();

        if (actorRecord == null) {
            return Optional.empty();
        }

        // Then, get the films for this actor
        List<FilmDTO> films = dsl.select(
                        FILM.FILM_ID,
                        FILM.TITLE,
                        FILM.DESCRIPTION,
                        FILM.RELEASE_YEAR,
                        FILM.LENGTH,
                        FILM.RENTAL_RATE,
                        FILM.RATING
                )
                .from(FILM)
                .join(FILM_ACTOR).on(FILM.FILM_ID.eq(FILM_ACTOR.FILM_ID))
                .where(FILM_ACTOR.ACTOR_ID.eq(UInteger.valueOf(actorId)))
                .orderBy(FILM.TITLE)
                .fetch(record -> new FilmDTO(
                        record.get(FILM.FILM_ID).longValue(),
                        record.get(FILM.TITLE),
                        record.get(FILM.DESCRIPTION),
                        record.get(FILM.RELEASE_YEAR) != null ? record.get(FILM.RELEASE_YEAR).getValue() : null,
                        record.get(FILM.LENGTH).intValue(),
                        record.get(FILM.RENTAL_RATE),
                        record.get(FILM.RATING) != null ? record.get(FILM.RATING).getLiteral() : null
                ));

        // Combine actor and films into ActorWithFilmsDTO
        ActorWithFilmsDTO actor = new ActorWithFilmsDTO(
                actorRecord.getActorId().longValue(),
                actorRecord.getFirstName(),
                actorRecord.getLastName(),
                films
        );

        return Optional.of(actor);
    }

}
