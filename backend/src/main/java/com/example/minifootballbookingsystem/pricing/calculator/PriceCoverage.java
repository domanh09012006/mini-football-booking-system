package com.example.minifootballbookingsystem.pricing.calculator;

import com.example.minifootballbookingsystem.common.time.TimeOfDay;
import com.example.minifootballbookingsystem.pitch.entity.PitchType;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Pure coverage analyzer checking whether price rules completely cover a venue's opening hours
 * for all active pitch types (zero Spring/DB dependencies).
 */
public final class PriceCoverage {

    private PriceCoverage() {
    }

    public record OpeningWindow(
        int weekday,
        TimeOfDay openTime,
        TimeOfDay closeTime
    ) {
        public OpeningWindow {
            if (weekday < 1 || weekday > 7) {
                throw new IllegalArgumentException("weekday phải từ 1 đến 7");
            }
            Objects.requireNonNull(openTime, "openTime không được null");
            Objects.requireNonNull(closeTime, "closeTime không được null");
            if (!openTime.isBefore(closeTime)) {
                throw new IllegalArgumentException("openTime phải trước closeTime");
            }
        }
    }

    public record CoverageGap(
        PitchType pitchType,
        int weekday,
        TimeOfDay from,
        TimeOfDay to
    ) {
    }

    public record CoverageResult(
        boolean complete,
        List<CoverageGap> gaps,
        List<String> notes
    ) {
        public CoverageResult {
            gaps = List.copyOf(gaps);
            notes = List.copyOf(notes);
        }
    }

    public static CoverageResult analyze(
        Set<PitchType> activePitchTypes,
        List<OpeningWindow> openingWindows,
        List<PriceRuleSpec> rules
    ) {
        Objects.requireNonNull(activePitchTypes, "activePitchTypes không được null");
        Objects.requireNonNull(openingWindows, "openingWindows không được null");
        Objects.requireNonNull(rules, "rules không được null");

        if (openingWindows.isEmpty()) {
            return new CoverageResult(
                true,
                List.of(),
                List.of("Cụm sân chưa cấu hình giờ mở cửa nên chưa thể kiểm tra khoảng thiếu giá.")
            );
        }

        if (activePitchTypes.isEmpty()) {
            return new CoverageResult(
                true,
                List.of(),
                List.of("Cụm sân chưa có sân đang hoạt động.")
            );
        }

        List<PitchType> sortedTypes = activePitchTypes.stream()
            .sorted(Comparator.comparingInt(Enum::ordinal))
            .toList();
        List<OpeningWindow> sortedWindows = openingWindows.stream()
            .sorted(Comparator.comparingInt(OpeningWindow::weekday))
            .toList();

        List<CoverageGap> gaps = new ArrayList<>();

        for (PitchType pitchType : sortedTypes) {
            List<PriceRuleSpec> typeRules = rules.stream()
                .filter(r -> r.pitchType() == pitchType)
                .toList();

            PriceCalculator.verifyNoOverlaps(pitchType, typeRules);

            for (OpeningWindow window : sortedWindows) {
                List<PriceRuleSpec> dayRules = typeRules.stream()
                    .filter(r -> r.weekdays().contains(window.weekday()))
                    .filter(r -> r.startTime().isBefore(window.closeTime()) && r.endTime().isAfter(window.openTime()))
                    .sorted(Comparator.comparing(PriceRuleSpec::startTime))
                    .toList();

                TimeOfDay cursor = window.openTime();
                for (PriceRuleSpec rule : dayRules) {
                    TimeOfDay segStart = TimeOfDay.max(cursor, rule.startTime());
                    TimeOfDay segEnd = TimeOfDay.min(window.closeTime(), rule.endTime());

                    if (cursor.isBefore(segStart)) {
                        gaps.add(new CoverageGap(pitchType, window.weekday(), cursor, segStart));
                    }
                    if (cursor.isBefore(segEnd)) {
                        cursor = segEnd;
                    }
                }

                if (cursor.isBefore(window.closeTime())) {
                    gaps.add(new CoverageGap(pitchType, window.weekday(), cursor, window.closeTime()));
                }
            }
        }

        return new CoverageResult(gaps.isEmpty(), gaps, List.of());
    }
}
