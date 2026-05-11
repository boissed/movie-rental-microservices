package com.example.filmservice.service;

import com.example.filmservice.config.PaginationConfig;
import com.example.filmservice.dto.FilmDTO;
import com.example.filmservice.dto.FilmWithActorsDTO;
import com.example.filmservice.dto.PagedResponse;
import com.example.filmservice.exception.FilmNotFoundException;
import com.example.filmservice.repository.FilmRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FilmService {

    private final FilmRepository filmRepository;

    public FilmWithActorsDTO findById(Long id) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("Film ID must be a positive number");
        }
        return filmRepository.findByIdWithActors(id)
                .orElseThrow(() -> new FilmNotFoundException("Film not found with id: " + id));
    }

    public PagedResponse<FilmDTO> findAll(Pageable pageable) {
        // Validation is already handled by ValidatingPageableResolver
        // No need for duplicate validation here

        // Extract page size from validated Pageable
        int pageSize = pageable.getPageSize();

        // Convert Spring's zero-based page to offset for JOOQ
        int offset = pageable.getPageNumber() * pageSize;
        int limit = pageSize;

        // Fetch data from repository
        List<FilmDTO> films = filmRepository.findAll(offset, limit, pageable.getSort());
        long total = filmRepository.count();

        // Calculate total pages
        int totalPages = (int) Math.ceil((double) total / pageSize);

        // Return 1-based page number to user (page + 1)
        return new PagedResponse<>(
                films,
                new PagedResponse.PaginationMetadata(
                        pageable.getPageNumber() + 1,  // Convert to 1-based for response
                        pageSize,
                        total,
                        totalPages
                )
        );
    }

    public List<FilmDTO> searchByTitle(String title) {
        if (title == null || title.trim().isEmpty()) {
            throw new IllegalArgumentException("Search title cannot be null or empty");
        }
        return filmRepository.searchByTitle(title.trim());
    }
}