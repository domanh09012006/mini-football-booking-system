package com.example.minifootballbookingsystem.venue.dto;

import java.time.Instant;

/**
 * Owner-facing representation of a venue (intentionally excludes {@code ownerId}).
 */
public record VenueResponse(
    Long id,
    String name,
    String slug,
    String address,
    String phone,
    String timezone,
    Integer slotStepMin,
    Integer minNoticeMin,
    Integer maxAdvanceDays,
    Integer cancelBeforeHours,
    Integer maxPendingPerPhone,
    Instant createdAt
) {
}
