package com.example.minifootballbookingsystem.booking.calculator;

import com.example.minifootballbookingsystem.common.time.TimeOfDay;

/**
 * Pure value object representing a venue's opening window for a single local calendar day.
 * Supports {@code 24:00} strictly as {@code closeTime} (end of day).
 */
public record DailyOpening(
    TimeOfDay openTime,
    TimeOfDay closeTime
) {
    public DailyOpening {
        if (openTime == null || closeTime == null) {
            throw new IllegalArgumentException("Giờ mở cửa và giờ đóng cửa không được null");
        }
        if (openTime.isEndOfDay()) {
            throw new IllegalArgumentException("Giờ mở cửa không được là 24:00");
        }
        if (!openTime.isBefore(closeTime)) {
            throw new IllegalArgumentException(
                "Giờ đóng cửa (" + closeTime + ") phải sau giờ mở cửa (" + openTime + ")"
            );
        }
    }
}

