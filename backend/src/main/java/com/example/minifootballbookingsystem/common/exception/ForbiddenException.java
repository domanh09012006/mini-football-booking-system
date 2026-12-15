package com.example.minifootballbookingsystem.common.exception;

/**
 * Thrown when the authenticated user is not permitted to access a resource (HTTP 403).
 */
public class ForbiddenException extends RuntimeException {

    public ForbiddenException(String message) {
        super(message);
    }
}
