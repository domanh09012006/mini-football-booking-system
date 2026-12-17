package com.example.minifootballbookingsystem.pricing.dto;

import com.example.minifootballbookingsystem.pitch.entity.PitchType;
import java.util.List;

/**
 * Request payload for creating or updating a venue price rule.
 * Times are accepted as raw {@code "HH:mm"} strings so invalid formats produce field-level 400 errors.
 */
public record SavePriceRuleRequest(
    PitchType pitchType,
    List<Integer> weekdays,
    String startTime,
    String endTime,
    Integer pricePerHour,
    String label
) {
    public SavePriceRuleRequest {
        if (label != null) {
            String trimmed = label.trim();
            label = trimmed.isEmpty() ? null : trimmed;
        }
    }
}
