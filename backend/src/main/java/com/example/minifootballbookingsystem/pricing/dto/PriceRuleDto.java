package com.example.minifootballbookingsystem.pricing.dto;

import com.example.minifootballbookingsystem.pitch.entity.PitchType;
import java.time.LocalTime;
import java.util.List;

/**
 * Pricing rule details returned in venue responses.
 */
public record PriceRuleDto(
    Long id,
    PitchType pitchType,
    List<Short> weekdays,
    LocalTime startTime,
    LocalTime endTime,
    Integer pricePerHour,
    String label
) {
}
