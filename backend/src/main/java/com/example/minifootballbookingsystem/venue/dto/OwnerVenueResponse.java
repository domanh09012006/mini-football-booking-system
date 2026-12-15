package com.example.minifootballbookingsystem.venue.dto;

import com.example.minifootballbookingsystem.pitch.dto.OpeningHourDto;
import com.example.minifootballbookingsystem.pitch.dto.PitchDto;
import com.example.minifootballbookingsystem.pricing.dto.PriceRuleDto;
import java.util.List;

/**
 * Owner-facing venue details including all pitches, opening hours, and price rules.
 */
public record OwnerVenueResponse(
    Long id,
    String name,
    String slug,
    String address,
    String phone,
    String timezone,
    Integer slotStepMin,
    Integer minNoticeMin,
    Integer maxAdvanceDays,
    Integer cancelBeforeHours,
    Integer maxPendingPerPhone,
    List<PitchDto> pitches,
    List<OpeningHourDto> openingHours,
    List<PriceRuleDto> priceRules
) {
}
