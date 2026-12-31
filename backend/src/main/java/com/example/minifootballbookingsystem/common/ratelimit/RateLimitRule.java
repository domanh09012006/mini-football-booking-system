package com.example.minifootballbookingsystem.common.ratelimit;

import java.time.Duration;

/**
 * Named rate-limit policies applied via {@link RateLimited}.
 */
public enum RateLimitRule {
    REGISTER("register", Duration.ofHours(1)) {
        @Override
        public int limit(RateLimitProperties props) {
            return props.getRegisterPerIpPerHour();
        }
    },
    PUBLIC_BOOKING("public-booking", Duration.ofHours(1)) {
        @Override
        public int limit(RateLimitProperties props) {
            return props.getBookingPerIpPerHour();
        }
    },
    AVAILABILITY("availability", Duration.ofMinutes(1)) {
        @Override
        public int limit(RateLimitProperties props) {
            return props.getAvailabilityPerIpPerMin();
        }
    },
    BOOKING_TOKEN("booking-token", Duration.ofMinutes(1)) {
        @Override
        public int limit(RateLimitProperties props) {
            return props.getBookingTokenPerIpPerMin();
        }
    };

    private final String keyPrefix;
    private final Duration window;

    RateLimitRule(String keyPrefix, Duration window) {
        this.keyPrefix = keyPrefix;
        this.window = window;
    }

    public String keyPrefix() {
        return keyPrefix;
    }

    public Duration window() {
        return window;
    }

    public abstract int limit(RateLimitProperties props);
}
