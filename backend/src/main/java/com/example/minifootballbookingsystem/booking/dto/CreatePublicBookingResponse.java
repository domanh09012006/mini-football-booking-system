package com.example.minifootballbookingsystem.booking.dto;

import com.example.minifootballbookingsystem.booking.entity.BookingStatus;
import com.example.minifootballbookingsystem.common.time.TimeOfDay;
import com.example.minifootballbookingsystem.pitch.entity.PitchType;
import java.time.Instant;

/**
 * Summary response returned after creating a public booking.
 * <p>Intentionally excludes internal booking ID, customer phone number, and owner ID.
 */
public record CreatePublicBookingResponse(
    String cancelToken,
    BookingStatus status,
    VenueInfo venue,
    PitchInfo pitch,
    TimeOfDay startTime,
    TimeOfDay endTime,
    Instant startAt,
    Instant endAt,
    Integer durationMin,
    Integer price,
    String customerName,
    String teamName,
    Instant cancelDeadline
) {
    public record VenueInfo(String name, String slug) {
    }

    public record PitchInfo(String name, PitchType type) {
    }
}
