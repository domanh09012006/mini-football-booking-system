package com.example.minifootballbookingsystem.booking.exception;

/**
 * Thrown when a customer attempts to cancel a booking after its cancellation deadline (HTTP 409).
 */
public class CancelDeadlinePassedException extends RuntimeException {

    private final String venuePhone;

    public CancelDeadlinePassedException(String message, String venuePhone) {
        super(message);
        this.venuePhone = venuePhone;
    }

    public String getVenuePhone() {
        return venuePhone;
    }
}
