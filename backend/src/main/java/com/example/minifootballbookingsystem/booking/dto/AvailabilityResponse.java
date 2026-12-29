package com.example.minifootballbookingsystem.booking.dto;

import com.example.minifootballbookingsystem.common.time.TimeOfDay;
import com.example.minifootballbookingsystem.pitch.entity.PitchType;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Public response DTO for pitch slot availability and pricing on a venue date.
 */
public record AvailabilityResponse(
    VenueSummary venue,
    LocalDate date,
    Integer durationMin,
    List<PitchAvailability> pitches
) {
    public record VenueSummary(
        String name,
        String slug,
        String timezone,
        Integer slotStepMin
    ) {
    }

    public record PitchAvailability(
        Long pitchId,
        String name,
        PitchType type,
        List<AvailableSlot> slots
    ) {
    }

    public record AvailableSlot(
        TimeOfDay startTime,
        TimeOfDay endTime,
        Instant startAt,
        Instant endAt,
        Integer price
    ) {
    }
}
