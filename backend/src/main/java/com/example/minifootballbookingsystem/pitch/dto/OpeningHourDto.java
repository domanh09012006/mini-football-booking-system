package com.example.minifootballbookingsystem.pitch.dto;

import java.time.LocalTime;

/**
 * Opening hour entry for a single weekday (1 = Monday .. 7 = Sunday).
 */
public record OpeningHourDto(
    Short weekday,
    LocalTime openTime,
    LocalTime closeTime
) {
}
