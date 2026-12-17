package com.example.minifootballbookingsystem.pricing.calculator;

import com.example.minifootballbookingsystem.common.time.TimeOfDay;

/**
 * Represents an unpriced half-open time interval {@code [from, to)}.
 */
public record TimeGap(
    TimeOfDay from,
    TimeOfDay to
) {
}
