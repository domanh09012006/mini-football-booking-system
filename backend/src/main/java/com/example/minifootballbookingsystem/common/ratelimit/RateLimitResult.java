package com.example.minifootballbookingsystem.common.ratelimit;

/**
 * Result of a rate-limit evaluation.
 *
 * @param allowed whether the request is permitted to proceed
 * @param retryAfterSeconds number of seconds to wait before retrying when denied (0 when allowed)
 */
public record RateLimitResult(boolean allowed, long retryAfterSeconds) {

    private static final RateLimitResult ALLOWED = new RateLimitResult(true, 0L);

    public static RateLimitResult allow() {
        return ALLOWED;
    }

    public static RateLimitResult deny(long retryAfterSeconds) {
        return new RateLimitResult(false, Math.max(1L, retryAfterSeconds));
    }
}
