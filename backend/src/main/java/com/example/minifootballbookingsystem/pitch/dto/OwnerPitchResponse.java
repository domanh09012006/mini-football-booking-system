package com.example.minifootballbookingsystem.pitch.dto;

import com.example.minifootballbookingsystem.pitch.entity.PitchType;

/**
 * Owner-facing pitch view including upcoming confirmed booking count.
 */
public record OwnerPitchResponse(
    Long id,
    String name,
    PitchType type,
    boolean active,
    long upcomingBookings
) {
}
