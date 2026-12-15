package com.example.minifootballbookingsystem.ai;

import com.example.minifootballbookingsystem.ai.dto.ParsedBookingIntent;
import java.time.LocalDate;

/**
 * Parses natural-language booking queries into structured search parameters.
 * TODO: Implement Claude API integration and stub implementations in the AI module phase.
 */
public interface IntentParser {

    ParsedBookingIntent parse(String query, LocalDate referenceDate);
}
