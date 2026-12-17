package com.example.minifootballbookingsystem.pricing.exception;

import com.example.minifootballbookingsystem.common.time.TimeOfDay;
import com.example.minifootballbookingsystem.pitch.entity.PitchType;
import java.util.List;

/**
 * Thrown when creating or updating a price rule overlaps with an existing rule
 * for the same venue, pitch type, and at least one common weekday (HTTP 409).
 */
public class PriceRuleOverlapException extends RuntimeException {

    private final ConflictDetail conflict;

    public PriceRuleOverlapException(String message, ConflictDetail conflict) {
        super(message);
        this.conflict = conflict;
    }

    public ConflictDetail getConflict() {
        return conflict;
    }

    public record ConflictDetail(
        Long id,
        PitchType pitchType,
        List<Integer> commonWeekdays,
        TimeOfDay startTime,
        TimeOfDay endTime,
        String label
    ) {
    }
}
