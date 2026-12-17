package com.example.minifootballbookingsystem.pitch.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

/**
 * Request payload for creating maintenance/closure windows across one or more pitches.
 */
public record CreateClosureRequest(
    @NotEmpty(message = "Phải chọn ít nhất 1 sân để đóng")
    @Size(min = 1, max = 30, message = "Chỉ được chọn từ 1 đến 30 sân mỗi lần")
    List<Long> pitchIds,

    @NotNull(message = "Thời điểm bắt đầu không được để trống")
    Instant startAt,

    @NotNull(message = "Thời điểm kết thúc không được để trống")
    Instant endAt,

    @Size(max = 200, message = "Lý do đóng sân tối đa 200 ký tự")
    String reason
) {
    public CreateClosureRequest {
        if (reason != null) {
            String trimmed = reason.trim();
            reason = trimmed.isEmpty() ? null : trimmed;
        }
    }
}
