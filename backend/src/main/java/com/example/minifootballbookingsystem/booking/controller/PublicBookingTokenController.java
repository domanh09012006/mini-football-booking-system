package com.example.minifootballbookingsystem.booking.controller;

import com.example.minifootballbookingsystem.booking.dto.PublicBookingDetailResponse;
import com.example.minifootballbookingsystem.booking.service.BookingService;
import com.example.minifootballbookingsystem.common.ratelimit.RateLimitRule;
import com.example.minifootballbookingsystem.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public endpoints for viewing and cancelling a booking via its unique cancel token.
 */
@RestController
@RequestMapping("/api/public/bookings")
@Tag(name = "Public Bookings", description = "Tra cứu và hủy lượt đặt sân bằng mã hủy")
public class PublicBookingTokenController {

    private final BookingService bookingService;

    public PublicBookingTokenController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    /**
     * Xem chi tiết lượt đặt sân theo {@code cancelToken} (không cần đăng nhập).
     */
    @GetMapping("/{cancelToken}")
    @RateLimited(RateLimitRule.BOOKING_TOKEN)
    @Operation(summary = "Xem chi tiết lượt đặt sân qua mã hủy")
    public ResponseEntity<PublicBookingDetailResponse> getBookingByToken(@PathVariable String cancelToken) {
        return ResponseEntity.ok(bookingService.getPublicBookingByToken(cancelToken));
    }

    /**
     * Hủy lượt đặt sân theo {@code cancelToken} (idempotent khi đã hủy, không cần đăng nhập).
     */
    @PostMapping("/{cancelToken}/cancel")
    @RateLimited(RateLimitRule.BOOKING_TOKEN)
    @Operation(summary = "Hủy lượt đặt sân qua mã hủy")
    public ResponseEntity<PublicBookingDetailResponse> cancelBooking(@PathVariable String cancelToken) {
        return ResponseEntity.ok(bookingService.cancelPublicBooking(cancelToken));
    }
}
