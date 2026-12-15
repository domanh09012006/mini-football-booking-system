package com.example.minifootballbookingsystem.ai.dto;

import com.example.minifootballbookingsystem.pitch.entity.PitchType;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Structured intent extracted from natural-language booking requests (planned for AI module).
 */
public record ParsedBookingIntent(
    LocalDate date,
    LocalTime startFrom,
    LocalTime startTo,
    Integer durationMin,
    PitchType pitchType
) {
}
