package com.example.minifootballbookingsystem.booking.dto;

import com.example.minifootballbookingsystem.booking.entity.BookingStatus;
import jakarta.validation.constraints.NotNull;

/**
 * Request payload for updating a booking's status by the venue owner.
 */
public record UpdateBookingStatusRequest(
    @NotNull(message = "Trạng thái không được để trống")
    BookingStatus status
) {
}
