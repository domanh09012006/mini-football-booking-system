package com.example.minifootballbookingsystem.booking.dto;

import com.example.minifootballbookingsystem.common.util.PhoneNumbers;
import com.example.minifootballbookingsystem.common.validation.ValidVietnamPhone;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

/**
 * Request payload for creating a manual (phone) booking by the venue owner.
 * <p>Unknown fields sent by the client (such as {@code price}, {@code status}, {@code source},
 * {@code ownerId}, or {@code venueId}) are intentionally ignored.
 */
public record CreateManualBookingRequest(
    @NotNull(message = "Cần chọn sân")
    Long pitchId,

    @NotNull(message = "Cần chọn giờ bắt đầu")
    Instant startAt,

    @NotNull(message = "Cần chọn thời lượng")
    Integer durationMin,

    @NotBlank(message = "Tên khách hàng không được để trống")
    @Size(min = 2, max = 100, message = "Tên khách hàng phải từ 2 đến 100 ký tự")
    String customerName,

    @NotBlank(message = "Số điện thoại không được để trống")
    @ValidVietnamPhone(message = PhoneNumbers.INVALID_MESSAGE)
    String phone,

    @Size(max = 80, message = "Tên đội tối đa 80 ký tự")
    String teamName
) {
    public CreateManualBookingRequest {
        customerName = customerName == null ? null : customerName.trim();
        phone = phone == null ? null : phone.trim();
        if (teamName != null) {
            String trimmed = teamName.trim();
            teamName = trimmed.isEmpty() ? null : trimmed;
        }
    }
}
