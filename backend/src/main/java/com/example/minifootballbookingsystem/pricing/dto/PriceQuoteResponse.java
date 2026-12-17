package com.example.minifootballbookingsystem.pricing.dto;

import com.example.minifootballbookingsystem.pricing.calculator.PriceSegment;
import com.example.minifootballbookingsystem.pricing.calculator.TimeGap;
import java.util.List;

/**
 * Response payload for {@code GET /api/owner/venues/{venueId}/price-quote}.
 * When price rules do not cover the requested window, returns HTTP 200 with {@code priceAvailable = false}
 * and {@code missing} intervals.
 */
public record PriceQuoteResponse(
    boolean priceAvailable,
    Integer total,
    List<PriceSegment> segments,
    List<TimeGap> missing
) {
    public static PriceQuoteResponse available(int total, List<PriceSegment> segments) {
        return new PriceQuoteResponse(true, total, segments, List.of());
    }

    public static PriceQuoteResponse unavailable(List<TimeGap> missing) {
        return new PriceQuoteResponse(false, null, List.of(), missing);
    }
}
