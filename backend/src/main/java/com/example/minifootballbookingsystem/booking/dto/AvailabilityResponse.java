package com.example.minifootballbookingsystem.booking.dto;

import com.example.minifootballbookingsystem.pitch.entity.PitchType;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Placeholder response DTO for pitch slot availability (planned in SlotCalculator/PriceCalculator phase).
 */
public record AvailabilityResponse(
    String venueSlug,
    LocalDate date,
    Integer durationMin,
    List<PitchAvailability> pitches
) {
    public record PitchAvailability(
        Long pitchId,
        String pitchName,
        PitchType pitchType,
        List<AvailableSlot> slots
    ) {
    }

    public record AvailableSlot(
        Instant startAt,
        Instant endAt,
        Integer price
    ) {
    }
}
