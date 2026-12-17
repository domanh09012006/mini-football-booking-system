package com.example.minifootballbookingsystem.pricing.calculator;

import java.util.List;

/**
 * Total price and per-segment breakdown computed by {@link PriceCalculator}.
 */
public record PriceQuote(
    int total,
    List<PriceSegment> segments
) {
    public PriceQuote {
        segments = List.copyOf(segments);
    }
}
