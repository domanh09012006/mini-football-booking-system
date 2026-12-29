package com.example.minifootballbookingsystem.booking.dto;

import com.example.minifootballbookingsystem.booking.entity.BookingSource;
import com.example.minifootballbookingsystem.booking.entity.BookingStatus;
import com.example.minifootballbookingsystem.common.time.TimeOfDay;
import com.example.minifootballbookingsystem.pitch.entity.PitchType;
import java.time.Instant;

/**
 * Owner-facing booking entry returned for the daily schedule grid and status updates.
 */
public record OwnerBookingResponse(
    Long id,
    Long venueId,
    Long pitchId,
    String pitchName,
    PitchType pitchType,
    String customerName,
    String phone,
    String teamName,
    Instant startAt,
    Instant endAt,
    Integer price,
    BookingStatus status,
    BookingSource source,
    Boolean seenByOwner,
    Instant createdAt,
    TimeOfDay startTime,
    TimeOfDay endTime,
    Boolean seen
) {
}
