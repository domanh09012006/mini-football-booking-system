package com.example.minifootballbookingsystem.booking.dto;

import com.example.minifootballbookingsystem.booking.entity.BookingStatus;
import java.time.Instant;

/**
 * Summary response returned after creating a public booking.
 */
public record CreatePublicBookingResponse(
    Long bookingId,
    String cancelToken,
    String pitchName,
    Instant startAt,
    Instant endAt,
    Integer price,
    BookingStatus status
) {
}
