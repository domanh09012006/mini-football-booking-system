package com.example.minifootballbookingsystem.pitch.controller;

import com.example.minifootballbookingsystem.auth.security.CurrentUser;
import com.example.minifootballbookingsystem.pitch.dto.OwnerOpeningHourItem;
import com.example.minifootballbookingsystem.pitch.dto.UpdateOpeningHourItem;
import com.example.minifootballbookingsystem.pitch.service.OpeningHourService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Owner-authenticated endpoints for reading and replacing weekly opening hours.
 */
@RestController
@RequestMapping("/api/owner/venues/{venueId}/opening-hours")
@Tag(name = "Owner Opening Hours", description = "Cấu hình giờ mở cửa 7 ngày trong tuần của cụm sân")
public class OwnerOpeningHourController {

    private final OpeningHourService openingHourService;

    public OwnerOpeningHourController(OpeningHourService openingHourService) {
        this.openingHourService = openingHourService;
    }

    @GetMapping
    @Operation(summary = "Lấy giờ mở cửa đủ 7 ngày trong tuần (1 = Thứ Hai .. 7 = Chủ nhật)")
    public ResponseEntity<List<OwnerOpeningHourItem>> getOpeningHours(@PathVariable Long venueId) {
        return ResponseEntity.ok(openingHourService.getOpeningHours(venueId, CurrentUser.requireId()));
    }

    @PutMapping
    @Operation(summary = "Thay thế toàn bộ cấu hình giờ mở cửa 7 ngày trong một giao dịch")
    public ResponseEntity<List<OwnerOpeningHourItem>> replaceOpeningHours(
        @PathVariable Long venueId,
        @RequestBody List<UpdateOpeningHourItem> items
    ) {
        return ResponseEntity.ok(
            openingHourService.replaceOpeningHours(venueId, CurrentUser.requireId(), items)
        );
    }
}
