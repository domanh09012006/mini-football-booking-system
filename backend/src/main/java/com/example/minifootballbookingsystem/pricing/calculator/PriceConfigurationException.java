package com.example.minifootballbookingsystem.pricing.calculator;

/**
 * Thrown when pricing rules supplied to {@link PriceCalculator} or {@link PriceCoverage}
 * contain invalid overlapping intervals for the same pitch type and weekday.
 */
public class PriceConfigurationException extends RuntimeException {

    public PriceConfigurationException(String message) {
        super(message);
    }
}
