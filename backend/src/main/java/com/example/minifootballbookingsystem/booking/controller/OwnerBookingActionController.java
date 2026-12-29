package com.example.minifootballbookingsystem.booking.controller;

import com.example.minifootballbookingsystem.auth.security.CurrentUser;
import com.example.minifootballbookingsystem.booking.dto.OwnerBookingResponse;
import com.example.minifootballbookingsystem.booking.dto.UpdateBookingStatusRequest;
import com.example.minifootballbookingsystem.booking.service.BookingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Owner-authenticated endpoints for updating status and seen state of individual bookings.
 */
@RestController
@RequestMapping("/api/owner/bookings")
@Tag(name = "Owner Booking Actions", description = "Cập nhật trạng thái và đánh dấu đã xem lượt đặt")
public class OwnerBookingActionController {

    private final BookingService bookingService;

    public OwnerBookingActionController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Cập nhật trạng thái lượt đặt (kiểm tra quyền sở hữu)")
    public ResponseEntity<OwnerBookingResponse> updateStatus(
        @PathVariable Long id,
        @Valid @RequestBody UpdateBookingStatusRequest request
    ) {
        return ResponseEntity.ok(
            bookingService.updateBookingStatus(id, CurrentUser.requireId(), request.status())
        );
    }

    @PostMapping("/{id}/seen")
    @Operation(summary = "Đánh dấu lượt đặt đã được chủ sân xem (idempotent)")
    public ResponseEntity<Void> markSeen(@PathVariable Long id) {
        bookingService.markBookingSeen(id, CurrentUser.requireId());
        return ResponseEntity.noContent().build();
    }
}
