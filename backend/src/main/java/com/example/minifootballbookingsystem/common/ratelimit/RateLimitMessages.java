package com.example.minifootballbookingsystem.common.ratelimit;

/**
 * Formats Vietnamese user-facing messages for HTTP 429 rate-limit responses.
 */
public final class RateLimitMessages {

    private RateLimitMessages() {
    }

    public static String formatWait(long retryAfterSeconds) {
        long seconds = Math.max(1L, retryAfterSeconds);
        if (seconds < 60L) {
            return seconds + " giây";
        }
        long minutes = (seconds + 59L) / 60L;
        return minutes + " phút";
    }

    public static String tooManyRequests(long retryAfterSeconds) {
        return "Bạn thao tác quá nhanh. Vui lòng thử lại sau " + formatWait(retryAfterSeconds) + ".";
    }
}
