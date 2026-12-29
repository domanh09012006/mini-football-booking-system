package com.example.minifootballbookingsystem.booking.controller;

import com.example.minifootballbookingsystem.auth.security.CurrentUser;
import com.example.minifootballbookingsystem.booking.dto.CreateManualBookingRequest;
import com.example.minifootballbookingsystem.booking.dto.CreateManualBookingResponse;
import com.example.minifootballbookingsystem.booking.dto.OwnerBookingResponse;
import com.example.minifootballbookingsystem.booking.dto.UnseenBookingCountResponse;
import com.example.minifootballbookingsystem.booking.service.BookingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Owner-authenticated endpoints for inspecting and creating venue bookings.
 */
@RestController
@RequestMapping("/api/owner/venues")
@Tag(name = "Owner Bookings", description = "Xem lịch đặt sân và tạo lịch thủ công của chủ sân")
public class OwnerBookingController {

    private final BookingService bookingService;

    public OwnerBookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @GetMapping("/{id}/bookings")
    @Operation(summary = "Lấy danh sách booking bắt đầu trong ngày của cụm sân (kiểm tra quyền sở hữu)")
    public ResponseEntity<List<OwnerBookingResponse>> getBookingsByDate(
        @PathVariable Long id,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return ResponseEntity.ok(bookingService.getOwnerBookingsForDate(id, CurrentUser.requireId(), date));
    }

    @GetMapping("/{id}/bookings/unseen-count")
    @Operation(summary = "Đếm số lượt đặt chưa xem còn hiệu lực của cụm sân")
    public ResponseEntity<UnseenBookingCountResponse> getUnseenBookingCount(@PathVariable Long id) {
        return ResponseEntity.ok(bookingService.getUnseenBookingCount(id, CurrentUser.requireId()));
    }

    @PostMapping("/{id}/bookings")
    @Operation(summary = "Chủ sân tạo lịch đặt thủ công (nguồn PHONE)")
    public ResponseEntity<CreateManualBookingResponse> createManualBooking(
        @PathVariable Long id,
        @Valid @RequestBody CreateManualBookingRequest request
    ) {
        CreateManualBookingResponse response = bookingService.createManualBooking(
            id, CurrentUser.requireId(), request
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
