package com.example.minifootballbookingsystem.pricing.dto;

import com.example.minifootballbookingsystem.pricing.calculator.PriceCoverage;
import java.util.List;

/**
 * Response payload for {@code GET /api/owner/venues/{venueId}/price-rules/coverage}.
 */
public record PriceCoverageResponse(
    boolean complete,
    List<PriceCoverage.CoverageGap> gaps,
    List<String> notes
) {
}
