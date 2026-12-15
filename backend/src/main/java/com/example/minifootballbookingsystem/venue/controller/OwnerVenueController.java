package com.example.minifootballbookingsystem.venue.controller;

import com.example.minifootballbookingsystem.auth.security.AuthUserDetails;
import com.example.minifootballbookingsystem.venue.dto.OwnerVenueResponse;
import com.example.minifootballbookingsystem.venue.service.VenueService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Owner-authenticated endpoints for managing owned venues.
 */
@RestController
@RequestMapping("/api/owner/venues")
@Tag(name = "Owner Venues", description = "Quản lý cụm sân của chủ sân")
public class OwnerVenueController {

    private final VenueService venueService;

    public OwnerVenueController(VenueService venueService) {
        this.venueService = venueService;
    }

    @GetMapping
    @Operation(summary = "Lấy danh sách cụm sân thuộc chủ sân đang đăng nhập")
    public ResponseEntity<List<OwnerVenueResponse>> getMyVenues(
        @AuthenticationPrincipal AuthUserDetails principal
    ) {
        return ResponseEntity.ok(venueService.getOwnerVenues(principal.getId()));
    }
}
