package com.example.minifootballbookingsystem.common.exception;

/**
 * Thrown when a client exceeds configured rate limits (HTTP 429).
 */
public class RateLimitExceededException extends RuntimeException {

    private final Long retryAfterSeconds;

    public RateLimitExceededException(String message) {
        super(message);
        this.retryAfterSeconds = null;
    }

    public RateLimitExceededException(String message, long retryAfterSeconds) {
        super(message);
        this.retryAfterSeconds = Math.max(1L, retryAfterSeconds);
    }

    public Long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
