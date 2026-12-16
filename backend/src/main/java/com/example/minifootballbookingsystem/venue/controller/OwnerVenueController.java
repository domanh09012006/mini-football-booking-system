package com.example.minifootballbookingsystem.venue.controller;

import com.example.minifootballbookingsystem.auth.security.CurrentUser;
import com.example.minifootballbookingsystem.venue.dto.CreateVenueRequest;
import com.example.minifootballbookingsystem.venue.dto.SlugAvailabilityResponse;
import com.example.minifootballbookingsystem.venue.dto.UpdateVenueRequest;
import com.example.minifootballbookingsystem.venue.dto.VenueResponse;
import com.example.minifootballbookingsystem.venue.service.VenueService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Owner-authenticated CRUD endpoints for managing owned venues.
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
    @Operation(summary = "Lấy danh sách cụm sân của chủ sân hiện tại (sắp xếp theo thời gian tạo)")
    public ResponseEntity<List<VenueResponse>> getMyVenues() {
        return ResponseEntity.ok(venueService.getOwnerVenues(CurrentUser.requireId()));
    }

    @PostMapping
    @Operation(summary = "Tạo cụm sân mới thuộc chủ sân đang đăng nhập")
    public ResponseEntity<VenueResponse> createVenue(@Valid @RequestBody CreateVenueRequest request) {
        VenueResponse created = venueService.createVenue(CurrentUser.requireId(), request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(created.id())
            .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping("/slug-available")
    @Operation(summary = "Kiểm tra slug có khả dụng để đăng ký hay không")
    public ResponseEntity<SlugAvailabilityResponse> checkSlugAvailable(
        @RequestParam(name = "slug", required = false, defaultValue = "") String slug
    ) {
        return ResponseEntity.ok(venueService.checkSlugAvailability(slug));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Xem chi tiết một cụm sân thuộc sở hữu của tôi")
    public ResponseEntity<VenueResponse> getVenue(@PathVariable Long id) {
        return ResponseEntity.ok(venueService.getOwnedVenue(id, CurrentUser.requireId()));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Cập nhật thông tin và chính sách cụm sân (slug không thay đổi)")
    public ResponseEntity<VenueResponse> updateVenue(
        @PathVariable Long id,
        @Valid @RequestBody UpdateVenueRequest request
    ) {
        return ResponseEntity.ok(venueService.updateVenue(id, CurrentUser.requireId(), request));
    }
}
