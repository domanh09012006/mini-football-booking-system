package com.example.minifootballbookingsystem.common.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class RateLimiterTest {

    static class FakeClock extends Clock {

        private final AtomicReference<Instant> now = new AtomicReference<>(
            Instant.parse("2026-12-30T03:00:00Z")
        );

        void advance(Duration duration) {
            now.updateAndGet(current -> current.plus(duration));
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now.get();
        }
    }

    @Test
    void allowsExactLimit_blocksNextWithRetryAfter_andRefillsAfterWait() {
        FakeClock clock = new FakeClock();
        RateLimiter limiter = new RateLimiter(clock);
        Duration window = Duration.ofMinutes(15);

        for (int i = 0; i < 5; i++) {
            assertThat(limiter.tryConsume("k1", 5, window).allowed())
                .as("Request %d phải được phép", i + 1)
                .isTrue();
        }

        RateLimitResult denied = limiter.tryConsume("k1", 5, window);
        assertThat(denied.allowed()).isFalse();
        assertThat(denied.retryAfterSeconds()).isEqualTo(180L); // 15m / 5 = 3m = 180s

        // Chưa hết thời gian chờ -> vẫn bị chặn
        clock.advance(Duration.ofSeconds(179));
        assertThat(limiter.tryConsume("k1", 5, window).allowed()).isFalse();

        // Đủ thời gian chờ 1 token (180s) -> cho phép lại 1 lượt
        clock.advance(Duration.ofSeconds(1));
        assertThat(limiter.tryConsume("k1", 5, window).allowed()).isTrue();
        assertThat(limiter.tryConsume("k1", 5, window).allowed()).isFalse();

        // Sau đủ cả cửa sổ -> hồi đầy hạn mức
        clock.advance(window);
        for (int i = 0; i < 5; i++) {
            assertThat(limiter.tryConsume("k1", 5, window).allowed()).isTrue();
        }
    }

    @Test
    void checkConsumeAndReset_workIndependentlyForLoginSemantics() {
        FakeClock clock = new FakeClock();
        RateLimiter limiter = new RateLimiter(clock);
        Duration window = Duration.ofMinutes(15);

        // check không trừ hạn mức
        for (int i = 0; i < 10; i++) {
            assertThat(limiter.check("pair", 5, window).allowed()).isTrue();
        }

        for (int i = 0; i < 5; i++) {
            limiter.consume("pair", 5, window);
        }
        RateLimitResult blocked = limiter.check("pair", 5, window);
        assertThat(blocked.allowed()).isFalse();
        assertThat(blocked.retryAfterSeconds()).isPositive();

        limiter.reset("pair");
        assertThat(limiter.check("pair", 5, window).allowed()).isTrue();
    }

    @Test
    void keysAreIndependent() {
        FakeClock clock = new FakeClock();
        RateLimiter limiter = new RateLimiter(clock);
        Duration window = Duration.ofMinutes(1);

        assertThat(limiter.tryConsume("ip:1.1.1.1", 1, window).allowed()).isTrue();
        assertThat(limiter.tryConsume("ip:1.1.1.1", 1, window).allowed()).isFalse();
        assertThat(limiter.tryConsume("ip:2.2.2.2", 1, window).allowed()).isTrue();
    }

    @Test
    void lazyCleanupRemovesExpiredKeys() {
        FakeClock clock = new FakeClock();
        RateLimiter limiter = new RateLimiter(clock, 100, 5);
        Duration window = Duration.ofSeconds(10);

        limiter.tryConsume("a", 2, window);
        limiter.tryConsume("b", 2, window);
        limiter.tryConsume("c", 2, window);
        assertThat(limiter.size()).isEqualTo(3);

        clock.advance(Duration.ofSeconds(11));
        // Kích hoạt lazy cleanup (mỗi 5 lần gọi)
        limiter.tryConsume("fresh-1", 2, window);
        limiter.tryConsume("fresh-2", 2, window);

        assertThat(limiter.size()).isEqualTo(2);
    }

    @Test
    void maxKeysCap_evictsSoonestExpiringKeysAndNeverThrows() {
        FakeClock clock = new FakeClock();
        RateLimiter limiter = new RateLimiter(clock, 3, 100);

        limiter.tryConsume("soon-1", 2, Duration.ofSeconds(5));
        limiter.tryConsume("later-1", 2, Duration.ofSeconds(60));
        limiter.tryConsume("soon-2", 2, Duration.ofSeconds(10));
        assertThat(limiter.size()).isEqualTo(3);

        // Vượt trần maxKeys=3 -> loại soon-1 (hết hạn sớm nhất)
        assertThat(limiter.tryConsume("new-1", 2, Duration.ofSeconds(120)).allowed()).isTrue();
        assertThat(limiter.size()).isLessThanOrEqualTo(3);

        // soon-1 đã bị loại nên được coi như khóa mới (đủ hạn mức)
        limiter.tryConsume("new-2", 2, Duration.ofSeconds(120));
        assertThat(limiter.size()).isLessThanOrEqualTo(3);
    }

    @Test
    void concurrentThreadsNeverExceedConfiguredLimit() throws Exception {
        FakeClock clock = new FakeClock();
        RateLimiter limiter = new RateLimiter(clock);
        Duration window = Duration.ofMinutes(1);
        int limit = 10;
        int threads = 32;

        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger allowedCount = new AtomicInteger();
        AtomicInteger deniedCount = new AtomicInteger();
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    start.await(10, TimeUnit.SECONDS);
                    if (limiter.tryConsume("shared-key", limit, window).allowed()) {
                        allowedCount.incrementAndGet();
                    } else {
                        deniedCount.incrementAndGet();
                    }
                    return null;
                }));
            }
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            for (Future<?> f : futures) {
                f.get(10, TimeUnit.SECONDS);
            }
        } finally {
            executor.shutdownNow();
            executor.awaitTermination(5, TimeUnit.SECONDS);
        }

        assertThat(allowedCount.get()).isEqualTo(limit);
        assertThat(deniedCount.get()).isEqualTo(threads - limit);
    }
}
