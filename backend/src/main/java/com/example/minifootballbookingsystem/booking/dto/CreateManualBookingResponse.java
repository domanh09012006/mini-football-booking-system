package com.example.minifootballbookingsystem.booking.dto;

import com.example.minifootballbookingsystem.booking.entity.BookingSource;
import com.example.minifootballbookingsystem.booking.entity.BookingStatus;
import com.example.minifootballbookingsystem.common.time.TimeOfDay;
import java.time.Instant;

/**
 * Response payload returned to the venue owner after creating a manual booking.
 * Includes {@code cancelToken} so the owner can share the management link with the customer.
 */
public record CreateManualBookingResponse(
    Long id,
    String cancelToken,
    Long pitchId,
    String pitchName,
    Instant startAt,
    Instant endAt,
    TimeOfDay startTime,
    TimeOfDay endTime,
    Integer price,
    BookingStatus status,
    BookingSource source
) {
}
