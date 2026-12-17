package com.example.minifootballbookingsystem.pitch.dto;

import com.example.minifootballbookingsystem.common.time.TimeOfDay;

/**
 * Opening hour entry for a single weekday (1 = Monday .. 7 = Sunday).
 */
public record OpeningHourDto(
    Short weekday,
    TimeOfDay openTime,
    TimeOfDay closeTime
) {
}
