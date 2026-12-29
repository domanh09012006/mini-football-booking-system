package com.example.minifootballbookingsystem.booking.calculator;

import java.time.Instant;

/**
 * Pure half-open candidate slot {@code [start, end)} returned by {@link SlotCalculator}.
 */
public record TimeSlot(
    Instant start,
    Instant end
) {
    public TimeSlot {
        if (start == null || end == null) {
            throw new IllegalArgumentException("Khung giờ không được chứa thời điểm null");
        }
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException(
                "Khung giờ không hợp lệ: end (" + end + ") phải sau start (" + start + ")"
            );
        }
    }
}

