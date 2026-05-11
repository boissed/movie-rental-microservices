package com.example.filmservice.exception;

public class ActorNotFoundException extends RuntimeException {
    public ActorNotFoundException(String message) {
        super(message);
    }
    
    public ActorNotFoundException(Long id) {
        super("Actor not found with id: " + id);
    }
}
