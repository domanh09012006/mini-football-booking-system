package com.example.minifootballbookingsystem.pitch.dto;

import com.example.minifootballbookingsystem.pitch.entity.PitchType;

/**
 * Pitch details returned in venue responses.
 */
public record PitchDto(
    Long id,
    String name,
    PitchType type,
    Boolean active
) {
}
