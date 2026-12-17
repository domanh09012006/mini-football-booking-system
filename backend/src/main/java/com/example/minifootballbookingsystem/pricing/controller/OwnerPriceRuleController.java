package com.example.minifootballbookingsystem.pricing.controller;

import com.example.minifootballbookingsystem.auth.security.CurrentUser;
import com.example.minifootballbookingsystem.pitch.entity.PitchType;
import com.example.minifootballbookingsystem.pricing.dto.PriceCoverageResponse;
import com.example.minifootballbookingsystem.pricing.dto.PriceQuoteResponse;
import com.example.minifootballbookingsystem.pricing.dto.PriceRuleResponse;
import com.example.minifootballbookingsystem.pricing.dto.SavePriceRuleRequest;
import com.example.minifootballbookingsystem.pricing.service.PriceRuleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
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
 * Owner-authenticated endpoints for managing pricing rules, checking coverage, and previewing price quotes.
 */
@RestController
@RequestMapping("/api/owner/venues/{venueId}")
@Tag(name = "Owner Pricing", description = "Quản lý bảng giá, kiểm tra độ phủ giá và xem trước giá đặt sân")
public class OwnerPriceRuleController {

    private final PriceRuleService priceRuleService;

    public OwnerPriceRuleController(PriceRuleService priceRuleService) {
        this.priceRuleService = priceRuleService;
    }

    @GetMapping("/price-rules")
    @Operation(summary = "Lấy danh sách quy tắc giá của cụm sân (sắp theo loại sân, thứ nhỏ nhất, giờ bắt đầu)")
    public ResponseEntity<List<PriceRuleResponse>> listPriceRules(@PathVariable Long venueId) {
        return ResponseEntity.ok(priceRuleService.listRules(venueId, CurrentUser.requireId()));
    }

    @PostMapping("/price-rules")
    @Operation(summary = "Thêm quy tắc giá mới (không chồng chéo, tối đa 100 quy tắc mỗi cụm)")
    public ResponseEntity<PriceRuleResponse> createPriceRule(
        @PathVariable Long venueId,
        @RequestBody SavePriceRuleRequest request
    ) {
        PriceRuleResponse created = priceRuleService.createRule(venueId, CurrentUser.requireId(), request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(created.id())
            .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/price-rules/{ruleId}")
    @Operation(summary = "Cập nhật quy tắc giá (không tính xung đột với chính nó)")
    public ResponseEntity<PriceRuleResponse> updatePriceRule(
        @PathVariable Long venueId,
        @PathVariable Long ruleId,
        @RequestBody SavePriceRuleRequest request
    ) {
        return ResponseEntity.ok(
            priceRuleService.updateRule(venueId, CurrentUser.requireId(), ruleId, request)
        );
    }

    @DeleteMapping("/price-rules/{ruleId}")
    @Operation(summary = "Xóa quy tắc giá (không ảnh hưởng giá đã lưu của các lượt đặt cũ)")
    public ResponseEntity<Void> deletePriceRule(
        @PathVariable Long venueId,
        @PathVariable Long ruleId
    ) {
        priceRuleService.deleteRule(venueId, CurrentUser.requireId(), ruleId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/price-rules/coverage")
    @Operation(summary = "Kiểm tra các khoảng giờ mở cửa chưa được phủ bảng giá cho các loại sân đang hoạt động")
    public ResponseEntity<PriceCoverageResponse> getCoverage(@PathVariable Long venueId) {
        return ResponseEntity.ok(priceRuleService.getCoverage(venueId, CurrentUser.requireId()));
    }

    @GetMapping("/price-quote")
    @Operation(summary = "Xem trước giá của một lượt đặt theo loại sân, ngày, giờ bắt đầu và thời lượng")
    public ResponseEntity<PriceQuoteResponse> getPriceQuote(
        @PathVariable Long venueId,
        @RequestParam(name = "pitchType", required = false) PitchType pitchType,
        @RequestParam(name = "date", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
        @RequestParam(name = "startTime", required = false) String startTime,
        @RequestParam(name = "durationMin", required = false) Integer durationMin
    ) {
        return ResponseEntity.ok(
            priceRuleService.getPriceQuote(venueId, CurrentUser.requireId(), pitchType, date, startTime, durationMin)
        );
    }
}
