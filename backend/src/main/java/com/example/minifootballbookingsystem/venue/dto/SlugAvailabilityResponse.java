package com.example.minifootballbookingsystem.venue.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Result of checking whether a venue slug can be registered.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SlugAvailabilityResponse(
    boolean available,
    String reason
) {
    public static final String REASON_TAKEN = "TAKEN";
    public static final String REASON_RESERVED = "RESERVED";
    public static final String REASON_INVALID = "INVALID";

    public static SlugAvailabilityResponse availableSlug() {
        return new SlugAvailabilityResponse(true, null);
    }

    public static SlugAvailabilityResponse unavailable(String reason) {
        return new SlugAvailabilityResponse(false, reason);
    }
}
