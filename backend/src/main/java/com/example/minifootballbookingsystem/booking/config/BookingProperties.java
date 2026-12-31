package com.example.minifootballbookingsystem.booking.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Booking concurrency and locking settings bound from {@code app.booking}.
 */
@ConfigurationProperties(prefix = "app.booking")
public class BookingProperties {

    private Duration lockTimeout = Duration.ofSeconds(3);

    public Duration getLockTimeout() {
        return lockTimeout;
    }

    public void setLockTimeout(Duration lockTimeout) {
        if (lockTimeout != null) {
            this.lockTimeout = lockTimeout;
        }
    }
}
