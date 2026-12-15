package com.example.minifootballbookingsystem.booking.controller;

import com.example.minifootballbookingsystem.booking.dto.AvailabilityResponse;
import com.example.minifootballbookingsystem.booking.dto.CreatePublicBookingRequest;
import com.example.minifootballbookingsystem.booking.dto.CreatePublicBookingResponse;
import com.example.minifootballbookingsystem.booking.service.AvailabilityService;
import com.example.minifootballbookingsystem.booking.service.BookingService;
import com.example.minifootballbookingsystem.pitch.entity.PitchType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public endpoints for checking availability and placing bookings (TODO placeholders in base phase).
 */
@RestController
@RequestMapping("/api/public/venues")
@Tag(name = "Public Bookings", description = "Tra cứu giờ trống và đặt sân công khai")
public class PublicBookingController {

    private final AvailabilityService availabilityService;
    private final BookingService bookingService;

    public PublicBookingController(AvailabilityService availabilityService, BookingService bookingService) {
        this.availabilityService = availabilityService;
        this.bookingService = bookingService;
    }

    /**
     * TODO: Trả khung giờ trống kèm giá theo từng sân (xem Javadoc ở {@link AvailabilityService#getAvailability}).
     */
    @GetMapping("/{slug}/availability")
    @Operation(summary = "[TODO] Lấy khung giờ trống kèm giá theo ngày và thời lượng")
    public ResponseEntity<AvailabilityResponse> getAvailability(
        @PathVariable String slug,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
        @RequestParam(defaultValue = "60") Integer durationMin,
        @RequestParam(required = false) PitchType pitchType
    ) {
        return ResponseEntity.ok(availabilityService.getAvailability(slug, date, durationMin, pitchType));
    }

    /**
     * TODO: Tạo lượt đặt sân công khai (xem Javadoc ở {@link BookingService#createPublicBooking}).
     */
    @PostMapping("/{slug}/bookings")
    @Operation(summary = "[TODO] Tạo lượt đặt sân công khai")
    public ResponseEntity<CreatePublicBookingResponse> createPublicBooking(
        @PathVariable String slug,
        @Valid @RequestBody CreatePublicBookingRequest request
    ) {
        return ResponseEntity.ok(bookingService.createPublicBooking(slug, request));
    }
}
