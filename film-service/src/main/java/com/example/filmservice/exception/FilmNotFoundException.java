package com.example.filmservice.exception;

public class FilmNotFoundException extends RuntimeException {
    public FilmNotFoundException(String message) {
        super(message);
    }
    
    public FilmNotFoundException(Long id) {
        super("Film not found with id: " + id);
    }
}
