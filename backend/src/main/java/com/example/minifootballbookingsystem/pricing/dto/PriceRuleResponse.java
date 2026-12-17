package com.example.minifootballbookingsystem.pricing.dto;

import com.example.minifootballbookingsystem.common.time.TimeOfDay;
import com.example.minifootballbookingsystem.pitch.entity.PitchType;
import java.util.List;

/**
 * Owner-facing price rule response with sorted weekdays and {@code "HH:mm"} times (supporting {@code "24:00"}).
 */
public record PriceRuleResponse(
    Long id,
    PitchType pitchType,
    List<Integer> weekdays,
    TimeOfDay startTime,
    TimeOfDay endTime,
    int pricePerHour,
    String label
) {
}
