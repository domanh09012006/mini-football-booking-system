package com.example.minifootballbookingsystem.pricing.calculator;

import com.example.minifootballbookingsystem.common.time.TimeOfDay;

/**
 * A single priced time slice inside a {@link PriceQuote}.
 */
public record PriceSegment(
    TimeOfDay from,
    TimeOfDay to,
    int minutes,
    int pricePerHour,
    String label,
    int amount
) {
}
