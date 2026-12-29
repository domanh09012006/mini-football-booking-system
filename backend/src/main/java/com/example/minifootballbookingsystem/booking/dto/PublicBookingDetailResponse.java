package com.example.minifootballbookingsystem.booking.dto;

import com.example.minifootballbookingsystem.booking.entity.BookingStatus;
import com.example.minifootballbookingsystem.common.time.TimeOfDay;
import com.example.minifootballbookingsystem.pitch.entity.PitchType;
import java.time.Instant;

/**
 * Public booking detail returned for {@code GET /api/public/bookings/{cancelToken}}
 * and {@code POST /api/public/bookings/{cancelToken}/cancel}.
 * <p>Intentionally excludes internal booking ID, customer phone number, owner ID, and cancel token.
 */
public record PublicBookingDetailResponse(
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
    Instant cancelDeadline,
    boolean canCancel,
    CancelBlockedReason cancelBlockedReason
) {
    public record VenueInfo(String name, String address, String phone, String slug) {
    }

    public record PitchInfo(String name, PitchType type) {
    }
}
