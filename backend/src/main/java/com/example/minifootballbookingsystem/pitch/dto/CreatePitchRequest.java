package com.example.minifootballbookingsystem.pitch.dto;

import com.example.minifootballbookingsystem.pitch.entity.PitchType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request payload for creating a pitch inside a venue.
 */
public record CreatePitchRequest(
    @NotBlank(message = "Tên sân không được để trống")
    @Size(min = 1, max = 80, message = "Tên sân phải từ 1 đến 80 ký tự")
    String name,

    @NotNull(message = "Loại sân không được để trống")
    PitchType type
) {
    public CreatePitchRequest {
        name = name == null ? null : name.trim();
    }
}
