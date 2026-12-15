package com.example.minifootballbookingsystem.booking.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

/**
 * Request payload for creating a public booking.
 */
public record CreatePublicBookingRequest(
    @NotNull(message = "Cần chọn sân")
    Long pitchId,

    @NotNull(message = "Cần chọn giờ bắt đầu")
    Instant startAt,

    @NotNull(message = "Cần chọn thời lượng")
    @Min(value = 30, message = "Thời lượng tối thiểu 30 phút")
    Integer durationMin,

    @NotBlank(message = "Tên khách hàng không được để trống")
    @Size(max = 100, message = "Tên khách hàng tối đa 100 ký tự")
    String customerName,

    @NotBlank(message = "Số điện thoại không được để trống")
    @Size(max = 20, message = "Số điện thoại tối đa 20 ký tự")
    String phone,

    @Size(max = 80, message = "Tên đội tối đa 80 ký tự")
    String teamName
) {
}
