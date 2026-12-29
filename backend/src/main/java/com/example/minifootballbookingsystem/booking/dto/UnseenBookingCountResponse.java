package com.example.minifootballbookingsystem.booking.dto;

import java.time.Instant;

/**
 * Response payload summarizing unseen active bookings for a venue.
 */
public record UnseenBookingCountResponse(
    long count,
    Instant since
) {
}
