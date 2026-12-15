package com.example.minifootballbookingsystem.common.exception;

/**
 * Thrown when request parameters or payloads violate domain rules (HTTP 400).
 */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}
