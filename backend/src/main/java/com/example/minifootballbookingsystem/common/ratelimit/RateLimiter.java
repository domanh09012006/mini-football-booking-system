package com.example.minifootballbookingsystem.common.ratelimit;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Thread-safe, in-memory rate limiter using a fixed-point integer <b>token bucket</b> algorithm.
 *
 * <p>Why token bucket over sliding-window counter:
 * <ul>
 *   <li>Constant O(1) memory per key with exact integer arithmetic (no floating-point drift).</li>
 *   <li>Smooth continuous refill avoids 2x boundary bursts at fixed window edges.</li>
 *   <li>Lossless expiry: a bucket expires once it refills back to full capacity.</li>
 *   <li>Clean {@code check}/{@code consume}/{@code reset} primitives for failed-login tracking.</li>
 * </ul>
 *
 * <p>Pure Java (zero Spring dependency). Uses per-key atomic {@link ConcurrentHashMap#compute}
 * updates (no global lock), lazy expiry cleanup, and a bounded {@code maxKeys} cap that evicts
 * soonest-to-expire entries first without throwing exceptions.
 */
public class RateLimiter {

    public static final int DEFAULT_MAX_KEYS = 10_000;
    public static final int DEFAULT_CLEANUP_EVERY_CALLS = 256;

    private record Bucket(long scaledTokens, long lastRefillMs, long expiresAtMs) {
    }

    private final Clock clock;
    private final int maxKeys;
    private final int cleanupEveryCalls;
    private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();
    private final AtomicLong callCount = new AtomicLong();

    public RateLimiter(Clock clock) {
        this(clock, DEFAULT_MAX_KEYS, DEFAULT_CLEANUP_EVERY_CALLS);
    }

    public RateLimiter(Clock clock, int maxKeys, int cleanupEveryCalls) {
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        if (maxKeys < 1) {
            throw new IllegalArgumentException("maxKeys must be >= 1");
        }
        if (cleanupEveryCalls < 1) {
            throw new IllegalArgumentException("cleanupEveryCalls must be >= 1");
        }
        this.maxKeys = maxKeys;
        this.cleanupEveryCalls = cleanupEveryCalls;
    }

    /**
     * Atomically checks quota and consumes 1 token if allowed.
     */
    public RateLimitResult tryConsume(String key, int limit, Duration window) {
        validateArgs(key, limit, window);
        long nowMs = clock.millis();
        long windowMs = window.toMillis();
        long capacity = Math.multiplyExact((long) limit, windowMs);

        maybeCleanup(nowMs);

        RateLimitResult[] outcome = new RateLimitResult[1];
        buckets.compute(key, (k, existing) -> {
            long currentTokens = refill(existing, capacity, limit, windowMs, nowMs);
            if (currentTokens < windowMs) {
                outcome[0] = RateLimitResult.deny(computeRetryAfterSeconds(currentTokens, limit, windowMs));
                long expiresAtMs = computeExpiresAtMs(nowMs, capacity, currentTokens, limit);
                return new Bucket(currentTokens, nowMs, expiresAtMs);
            }
            long remaining = currentTokens - windowMs;
            outcome[0] = RateLimitResult.allow();
            long expiresAtMs = computeExpiresAtMs(nowMs, capacity, remaining, limit);
            return new Bucket(remaining, nowMs, expiresAtMs);
        });

        enforceMaxKeys(nowMs);
        return outcome[0];
    }

    /**
     * Read-only quota check (does NOT consume a token). Useful for checking login lockouts
     * before verifying passwords.
     */
    public RateLimitResult check(String key, int limit, Duration window) {
        validateArgs(key, limit, window);
        long nowMs = clock.millis();
        long windowMs = window.toMillis();
        long capacity = Math.multiplyExact((long) limit, windowMs);

        maybeCleanup(nowMs);

        Bucket existing = buckets.get(key);
        if (existing == null || existing.expiresAtMs() <= nowMs) {
            return RateLimitResult.allow();
        }
        long currentTokens = refill(existing, capacity, limit, windowMs, nowMs);
        if (currentTokens >= windowMs) {
            return RateLimitResult.allow();
        }
        return RateLimitResult.deny(computeRetryAfterSeconds(currentTokens, limit, windowMs));
    }

    /**
     * Consumes 1 token unconditionally (flooring at 0). Used to record failed login attempts.
     */
    public void consume(String key, int limit, Duration window) {
        validateArgs(key, limit, window);
        long nowMs = clock.millis();
        long windowMs = window.toMillis();
        long capacity = Math.multiplyExact((long) limit, windowMs);

        maybeCleanup(nowMs);

        buckets.compute(key, (k, existing) -> {
            long currentTokens = refill(existing, capacity, limit, windowMs, nowMs);
            long remaining = currentTokens >= windowMs ? currentTokens - windowMs : 0L;
            long expiresAtMs = computeExpiresAtMs(nowMs, capacity, remaining, limit);
            return new Bucket(remaining, nowMs, expiresAtMs);
        });

        enforceMaxKeys(nowMs);
    }

    /**
     * Clears the bucket for {@code key} (e.g., after a successful login for an (IP, email) pair).
     */
    public void reset(String key) {
        if (key != null) {
            buckets.remove(key);
        }
    }

    public void clear() {
        buckets.clear();
    }

    public int size() {
        return buckets.size();
    }

    private void maybeCleanup(long nowMs) {
        long count = callCount.incrementAndGet();
        if (count % cleanupEveryCalls == 0) {
            removeExpired(nowMs);
        }
    }

    private void removeExpired(long nowMs) {
        buckets.entrySet().removeIf(entry -> entry.getValue().expiresAtMs() <= nowMs);
    }

    private void enforceMaxKeys(long nowMs) {
        if (buckets.size() <= maxKeys) {
            return;
        }
        removeExpired(nowMs);
        int excess = buckets.size() - maxKeys;
        if (excess <= 0) {
            return;
        }

        List<Map.Entry<String, Bucket>> snapshot = new ArrayList<>(buckets.entrySet());
        snapshot.sort(Comparator.comparingLong(e -> e.getValue().expiresAtMs()));
        int toEvict = Math.max(0, snapshot.size() - maxKeys);
        for (int i = 0; i < toEvict; i++) {
            Map.Entry<String, Bucket> entry = snapshot.get(i);
            buckets.remove(entry.getKey(), entry.getValue());
        }
    }

    private static long refill(Bucket existing, long capacity, int limit, long windowMs, long nowMs) {
        if (existing == null || existing.expiresAtMs() <= nowMs) {
            return capacity;
        }
        long elapsedMs = Math.max(0L, nowMs - existing.lastRefillMs());
        if (elapsedMs >= windowMs || existing.scaledTokens() >= capacity) {
            return capacity;
        }
        long deficit = capacity - existing.scaledTokens();
        long add = elapsedMs > deficit / limit ? deficit : elapsedMs * limit;
        return existing.scaledTokens() + add;
    }

    private static long computeRetryAfterSeconds(long currentTokens, int limit, long windowMs) {
        long needed = Math.max(1L, windowMs - currentTokens);
        long waitMs = (needed + limit - 1L) / limit;
        return Math.max(1L, (waitMs + 999L) / 1000L);
    }

    private static long computeExpiresAtMs(long nowMs, long capacity, long remainingTokens, int limit) {
        long deficit = Math.max(0L, capacity - remainingTokens);
        long fullRefillMs = deficit == 0L ? 0L : (deficit + limit - 1L) / limit;
        return nowMs + fullRefillMs;
    }

    private static void validateArgs(String key, int limit, Duration window) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("key must not be blank");
        }
        if (limit < 1) {
            throw new IllegalArgumentException("limit must be >= 1");
        }
        if (window == null || window.isZero() || window.isNegative() || window.toMillis() < 1) {
            throw new IllegalArgumentException("window must be positive (>= 1ms)");
        }
    }
}
