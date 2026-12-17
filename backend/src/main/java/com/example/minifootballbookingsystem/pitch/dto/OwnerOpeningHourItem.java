package com.example.minifootballbookingsystem.pitch.dto;

import com.example.minifootballbookingsystem.common.time.TimeOfDay;

/**
 * Owner-facing opening hours entry for a single weekday (1 = Monday .. 7 = Sunday).
 * When {@code closed == true}, both {@code openTime} and {@code closeTime} are {@code null}.
 */
public record OwnerOpeningHourItem(
    int weekday,
    boolean closed,
    TimeOfDay openTime,
    TimeOfDay closeTime
) {
}
