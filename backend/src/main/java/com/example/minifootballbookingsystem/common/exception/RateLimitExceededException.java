package com.example.minifootballbookingsystem.common.exception;

/**
 * Thrown when a client exceeds configured rate limits (HTTP 429).
 */
public class RateLimitExceededException extends RuntimeException {

    public RateLimitExceededException(String message) {
        super(message);
    }
}
