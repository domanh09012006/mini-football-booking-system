package com.example.minifootballbookingsystem.booking.dto;

/**
 * Reason why a booking cannot currently be cancelled via its public cancel link.
 */
public enum CancelBlockedReason {
    ALREADY_CANCELLED,
    DEADLINE_PASSED,
    NOT_CANCELLABLE
}
