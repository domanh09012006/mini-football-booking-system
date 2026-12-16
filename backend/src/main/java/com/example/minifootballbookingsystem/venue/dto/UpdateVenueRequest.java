package com.example.minifootballbookingsystem.venue.dto;

import com.example.minifootballbookingsystem.common.util.PhoneNumbers;
import com.example.minifootballbookingsystem.common.validation.ValidVietnamPhone;
import com.example.minifootballbookingsystem.venue.validation.AllowedSlotStep;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload for updating an existing venue.
 * <p>Slug is intentionally omitted because a venue's slug is immutable after creation.
 */
public record UpdateVenueRequest(
    @NotBlank(message = "Tên cụm sân không được để trống")
    @Size(min = 2, max = 120, message = "Tên cụm sân phải từ 2 đến 120 ký tự")
    String name,

    @NotBlank(message = "Địa chỉ không được để trống")
    @Size(max = 255, message = "Địa chỉ tối đa 255 ký tự")
    String address,

    @NotBlank(message = "Số điện thoại không được để trống")
    @ValidVietnamPhone(message = PhoneNumbers.INVALID_MESSAGE)
    String phone,

    @AllowedSlotStep
    Integer slotStepMin,

    @Min(value = 0, message = "Thời gian đặt trước tối thiểu phải lớn hơn hoặc bằng 0 phút")
    Integer minNoticeMin,

    @Min(value = 1, message = "Số ngày đặt trước tối đa phải từ 1 đến 180 ngày")
    @Max(value = 180, message = "Số ngày đặt trước tối đa phải từ 1 đến 180 ngày")
    Integer maxAdvanceDays,

    @Min(value = 0, message = "Thời gian cho phép hủy trước phải lớn hơn hoặc bằng 0 giờ")
    Integer cancelBeforeHours,

    @Min(value = 1, message = "Số lượt đặt chờ tối đa mỗi số điện thoại phải lớn hơn hoặc bằng 1")
    Integer maxPendingPerPhone
) {
    public UpdateVenueRequest {
        name = name == null ? null : name.trim();
        address = address == null ? null : address.trim();
        phone = phone == null ? null : phone.trim();
    }
}
