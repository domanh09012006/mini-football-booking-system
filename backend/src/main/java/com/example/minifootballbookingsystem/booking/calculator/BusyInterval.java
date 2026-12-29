package com.example.minifootballbookingsystem.booking.calculator;

import java.time.Instant;

/**
 * Pure half-open busy interval {@code [start, end)} representing a non-cancelled booking
 * or a pitch maintenance closure.
 */
public record BusyInterval(
    Instant start,
    Instant end
) {
    public BusyInterval {
        if (start == null || end == null) {
            throw new IllegalArgumentException("Khoảng bận không được chứa thời điểm null");
        }
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException(
                "Khoảng bận không hợp lệ: end (" + end + ") phải sau start (" + start + ")"
            );
        }
    }
}

