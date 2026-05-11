package com.example.filmservice.repository;

import com.example.filmservice.dto.ActorDTO;
import com.example.filmservice.dto.FilmDTO;
import com.example.filmservice.dto.FilmWithActorsDTO;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.jooq.SortField;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static com.example.filmservice.jooq.Tables.FILM;
import static com.example.filmservice.jooq.Tables.ACTOR;
import static com.example.filmservice.jooq.Tables.FILM_ACTOR;

@Repository
@RequiredArgsConstructor
public class FilmRepository {

    private final DSLContext dsl;

    public Optional<FilmWithActorsDTO> findByIdWithActors(Long id) {
        // First, get the film
        var filmRecord = dsl.selectFrom(FILM)
                .where(FILM.FILM_ID.eq(org.jooq.types.UInteger.valueOf(id)))
                .fetchOne();

        if (filmRecord == null) {
            return Optional.empty();
        }

        // Then, get the actors for this film
        List<ActorDTO> actors = dsl.select(ACTOR.ACTOR_ID, ACTOR.FIRST_NAME, ACTOR.LAST_NAME)
                .from(ACTOR)
                .join(FILM_ACTOR).on(ACTOR.ACTOR_ID.eq(FILM_ACTOR.ACTOR_ID))
                .where(FILM_ACTOR.FILM_ID.eq(org.jooq.types.UInteger.valueOf(id)))
                .orderBy(ACTOR.FIRST_NAME, ACTOR.LAST_NAME)
                .fetch(record -> new ActorDTO(
                        record.get(ACTOR.ACTOR_ID).longValue(),
                        record.get(ACTOR.FIRST_NAME),
                        record.get(ACTOR.LAST_NAME)
                ));

        // Combine film and actors into FilmWithActorsDTO
        FilmWithActorsDTO film = new FilmWithActorsDTO(
                filmRecord.getFilmId().longValue(),
                filmRecord.getTitle(),
                filmRecord.getDescription(),
                filmRecord.getReleaseYear() != null ? filmRecord.getReleaseYear().getValue() : null,
                filmRecord.getLength().intValue(),
                filmRecord.getRentalRate(),
                filmRecord.getRating() != null ? filmRecord.getRating().getLiteral() : null,
                actors
        );

        return Optional.of(film);
    }

    public Optional<FilmDTO> findById(Long id) {
        FilmDTO film = dsl.selectFrom(FILM)
                .where(FILM.FILM_ID.eq(org.jooq.types.UInteger.valueOf(id)))
                .fetchOne(record -> new FilmDTO(
                        record.getFilmId().longValue(),
                        record.getTitle(),
                        record.getDescription(),
                        record.getReleaseYear() != null ? record.getReleaseYear().getValue() : null,
                        record.getLength().intValue(),
                        record.getRentalRate(),
                        record.getRating() != null ? record.getRating().getLiteral() : null
                ));
        return Optional.ofNullable(film);
    }

    public List<FilmDTO> findAll(int offset, int limit, Sort sort) {
        return dsl.selectFrom(FILM)
                .orderBy(convertSortToJooq(sort))
                .limit(limit)
                .offset(offset)
                .fetch(record -> new FilmDTO(
                        record.getFilmId().longValue(),
                        record.getTitle(),
                        record.getDescription(),
                        record.getReleaseYear() != null ? record.getReleaseYear().getValue() : null,
                        record.getLength().intValue(),
                        record.getRentalRate(),
                        record.getRating() != null ? record.getRating().getLiteral() : null
                ));
    }

    public long count() {
        return dsl.selectCount()
                .from(FILM)
                .fetchSingle()
                .value1();
    }

    public List<FilmDTO> searchByTitle(String title) {
        return dsl.selectFrom(FILM)
                .where(FILM.TITLE.containsIgnoreCase(title))
                .fetch(record -> new FilmDTO(
                        record.getFilmId().longValue(),
                        record.getTitle(),
                        record.getDescription(),
                        record.getReleaseYear() != null ? record.getReleaseYear().getValue() : null,
                        record.getLength().intValue(),
                        record.getRentalRate(),
                        record.getRating() != null ? record.getRating().getLiteral() : null
                ));
    }

    /**
     * Convert Spring Data Sort to JOOQ SortField
     */
    private List<SortField<?>> convertSortToJooq(Sort sort) {
        List<SortField<?>> sortFields = new ArrayList<>();

        if (sort.isUnsorted()) {
            // Default sort: by film_id ascending
            sortFields.add(FILM.FILM_ID.asc());
            return sortFields;
        }

        for (Sort.Order order : sort) {
            var field = switch (order.getProperty().toLowerCase()) {
                case "filmid", "film_id" -> FILM.FILM_ID;
                case "title" -> FILM.TITLE;
                case "releaseyear", "release_year" -> FILM.RELEASE_YEAR;
                case "length" -> FILM.LENGTH;
                case "rentalrate", "rental_rate" -> FILM.RENTAL_RATE;
                case "rating" -> FILM.RATING;
                default -> throw new IllegalArgumentException(
                        "Invalid sort property: " + order.getProperty() +
                                ". Allowed: filmId, title, releaseYear, length, rentalRate, rating"
                );
            };

            sortFields.add(order.isAscending() ? field.asc() : field.desc());
        }

        return sortFields;
    }
}