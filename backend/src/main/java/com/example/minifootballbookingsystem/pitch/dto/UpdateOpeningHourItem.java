package com.example.minifootballbookingsystem.pitch.dto;

/**
 * Single weekday item in {@code PUT /api/owner/venues/{venueId}/opening-hours}.
 * Times are accepted as raw strings ({@code "HH:mm"}) so invalid values produce field-level 400 errors.
 */
public record UpdateOpeningHourItem(
    Integer weekday,
    Boolean closed,
    String openTime,
    String closeTime
) {
}
