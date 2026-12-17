package com.example.minifootballbookingsystem.pricing.dto;

import com.example.minifootballbookingsystem.common.time.TimeOfDay;
import com.example.minifootballbookingsystem.pitch.entity.PitchType;
import java.util.List;

/**
 * Pricing rule details returned in public venue responses.
 */
public record PriceRuleDto(
    Long id,
    PitchType pitchType,
    List<Short> weekdays,
    TimeOfDay startTime,
    TimeOfDay endTime,
    Integer pricePerHour,
    String label
) {
}
