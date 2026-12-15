package com.example.minifootballbookingsystem.booking.controller;

import com.example.minifootballbookingsystem.auth.security.AuthUserDetails;
import com.example.minifootballbookingsystem.booking.dto.OwnerBookingResponse;
import com.example.minifootballbookingsystem.booking.service.BookingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Owner-authenticated endpoints for inspecting venue bookings.
 */
@RestController
@RequestMapping("/api/owner/venues")
@Tag(name = "Owner Bookings", description = "Xem lịch đặt sân của chủ sân")
public class OwnerBookingController {

    private final BookingService bookingService;

    public OwnerBookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @GetMapping("/{id}/bookings")
    @Operation(summary = "Lấy danh sách booking trong ngày của cụm sân (kiểm tra quyền sở hữu)")
    public ResponseEntity<List<OwnerBookingResponse>> getBookingsByDate(
        @AuthenticationPrincipal AuthUserDetails principal,
        @PathVariable Long id,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return ResponseEntity.ok(bookingService.getOwnerBookingsForDate(id, principal.getId(), date));
    }
}
