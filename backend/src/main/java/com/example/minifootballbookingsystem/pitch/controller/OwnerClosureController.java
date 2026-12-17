package com.example.minifootballbookingsystem.pitch.controller;

import com.example.minifootballbookingsystem.auth.security.CurrentUser;
import com.example.minifootballbookingsystem.pitch.dto.ClosureResponse;
import com.example.minifootballbookingsystem.pitch.dto.CreateClosureRequest;
import com.example.minifootballbookingsystem.pitch.dto.CreateClosuresResponse;
import com.example.minifootballbookingsystem.pitch.service.ClosureService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Owner-authenticated endpoints for managing pitch maintenance / closure windows.
 */
@RestController
@RequestMapping("/api/owner/venues/{venueId}/closures")
@Tag(name = "Owner Closures", description = "Quản lý lịch bảo trì và đóng sân tạm thời")
public class OwnerClosureController {

    private final ClosureService closureService;

    public OwnerClosureController(ClosureService closureService) {
        this.closureService = closureService;
    }

    @GetMapping
    @Operation(summary = "Lấy danh sách khoảng đóng sân (mặc định chỉ lấy khoảng chưa kết thúc)")
    public ResponseEntity<List<ClosureResponse>> listClosures(
        @PathVariable Long venueId,
        @RequestParam(name = "includePast", defaultValue = "false") boolean includePast
    ) {
        return ResponseEntity.ok(
            closureService.listClosures(venueId, CurrentUser.requireId(), includePast)
        );
    }

    @PostMapping
    @Operation(summary = "Tạo lịch đóng sân cho một hoặc nhiều sân và báo số lượt đặt bị ảnh hưởng")
    public ResponseEntity<CreateClosuresResponse> createClosures(
        @PathVariable Long venueId,
        @Valid @RequestBody CreateClosureRequest request
    ) {
        CreateClosuresResponse response = closureService.createClosures(
            venueId,
            CurrentUser.requireId(),
            request
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @DeleteMapping("/{closureId}")
    @Operation(summary = "Xóa một khoảng đóng sân thuộc cụm sân")
    public ResponseEntity<Void> deleteClosure(
        @PathVariable Long venueId,
        @PathVariable Long closureId
    ) {
        closureService.deleteClosure(venueId, CurrentUser.requireId(), closureId);
        return ResponseEntity.noContent().build();
    }
}
