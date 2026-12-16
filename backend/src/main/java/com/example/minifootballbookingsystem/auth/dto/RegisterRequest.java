package com.example.minifootballbookingsystem.auth.dto;

import com.example.minifootballbookingsystem.common.util.PhoneNumbers;
import com.example.minifootballbookingsystem.common.validation.ValidVietnamPhone;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload for owner registration.
 */
public record RegisterRequest(
    @NotBlank(message = "Email không được để trống")
    @Email(message = "Email không đúng định dạng")
    @Size(max = 255, message = "Email tối đa 255 ký tự")
    String email,

    @NotBlank(message = "Mật khẩu không được để trống")
    @Size(min = 8, message = "Mật khẩu phải có ít nhất 8 ký tự")
    @MaxUtf8Bytes(value = 72, message = "Mật khẩu không được vượt quá 72 byte (UTF-8)")
    String password,

    @NotBlank(message = "Số điện thoại không được để trống")
    @ValidVietnamPhone(message = PhoneNumbers.INVALID_MESSAGE)
    String phone
) {
    public RegisterRequest {
        email = email == null ? null : email.trim();
    }
}
