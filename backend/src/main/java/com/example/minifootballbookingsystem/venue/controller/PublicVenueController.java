package com.example.minifootballbookingsystem.venue.controller;

import com.example.minifootballbookingsystem.venue.dto.PublicVenueResponse;
import com.example.minifootballbookingsystem.venue.service.VenueService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public endpoints for viewing venue details, pitches, and pricing rules.
 */
@RestController
@RequestMapping("/api/public/venues")
@Tag(name = "Public Venues", description = "Thông tin công khai về cụm sân")
public class PublicVenueController {

    private final VenueService venueService;

    public PublicVenueController(VenueService venueService) {
        this.venueService = venueService;
    }

    @GetMapping("/{slug}")
    @Operation(summary = "Lấy thông tin cụm sân, danh sách sân và bảng giá theo slug")
    public ResponseEntity<PublicVenueResponse> getPublicVenue(@PathVariable String slug) {
        return ResponseEntity.ok(venueService.getPublicVenueBySlug(slug));
    }
}
