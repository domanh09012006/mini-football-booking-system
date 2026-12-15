package com.example.minifootballbookingsystem.common.exception;

/**
 * Thrown when an operation conflicts with existing state or uniqueness constraints (HTTP 409).
 */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
