package com.example.minifootballbookingsystem.pitch.controller;

import com.example.minifootballbookingsystem.auth.security.CurrentUser;
import com.example.minifootballbookingsystem.pitch.dto.CreatePitchRequest;
import com.example.minifootballbookingsystem.pitch.dto.OwnerPitchResponse;
import com.example.minifootballbookingsystem.pitch.dto.UpdatePitchRequest;
import com.example.minifootballbookingsystem.pitch.service.PitchService;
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
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Owner-authenticated endpoints for managing pitches within an owned venue.
 */
@RestController
@RequestMapping("/api/owner/venues/{venueId}/pitches")
@Tag(name = "Owner Pitches", description = "Quản lý danh sách sân thuộc cụm sân")
public class OwnerPitchController {

    private final PitchService pitchService;

    public OwnerPitchController(PitchService pitchService) {
        this.pitchService = pitchService;
    }

    @GetMapping
    @Operation(summary = "Lấy danh sách sân của cụm sân (sắp theo tên) kèm số lượt đặt sắp tới")
    public ResponseEntity<List<OwnerPitchResponse>> listPitches(@PathVariable Long venueId) {
        return ResponseEntity.ok(pitchService.listOwnerPitches(venueId, CurrentUser.requireId()));
    }

    @PostMapping
    @Operation(summary = "Thêm sân mới cho cụm sân (tối đa 30 sân, mặc định đang hoạt động)")
    public ResponseEntity<OwnerPitchResponse> createPitch(
        @PathVariable Long venueId,
        @Valid @RequestBody CreatePitchRequest request
    ) {
        OwnerPitchResponse created = pitchService.createPitch(venueId, CurrentUser.requireId(), request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(created.id())
            .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{pitchId}")
    @Operation(summary = "Cập nhật tên, loại sân và trạng thái bật/tắt của sân")
    public ResponseEntity<OwnerPitchResponse> updatePitch(
        @PathVariable Long venueId,
        @PathVariable Long pitchId,
        @Valid @RequestBody UpdatePitchRequest request
    ) {
        return ResponseEntity.ok(
            pitchService.updatePitch(venueId, CurrentUser.requireId(), pitchId, request)
        );
    }
}
