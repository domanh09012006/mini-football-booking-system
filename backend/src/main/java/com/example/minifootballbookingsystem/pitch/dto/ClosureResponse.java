package com.example.minifootballbookingsystem.pitch.dto;

import java.time.Instant;

/**
 * Owner-facing view of a pitch closure/maintenance window.
 */
public record ClosureResponse(
    Long id,
    Long pitchId,
    String pitchName,
    Instant startAt,
    Instant endAt,
    String reason
) {
}
