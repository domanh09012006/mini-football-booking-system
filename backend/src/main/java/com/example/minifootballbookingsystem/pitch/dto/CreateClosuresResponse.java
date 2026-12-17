package com.example.minifootballbookingsystem.pitch.dto;

import java.util.List;

/**
 * Response for {@code POST /api/owner/venues/{venueId}/closures}, listing created closures
 * and the count of overlapping confirmed bookings per affected pitch (bookings are NOT auto-cancelled).
 */
public record CreateClosuresResponse(
    List<ClosureResponse> closures,
    List<PitchBookingConflict> conflictingBookings,
    long totalConflictingBookings
) {
    public record PitchBookingConflict(
        Long pitchId,
        String pitchName,
        long count
    ) {
    }
}
