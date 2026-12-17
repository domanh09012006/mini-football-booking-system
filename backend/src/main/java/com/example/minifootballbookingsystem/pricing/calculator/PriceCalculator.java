package com.example.minifootballbookingsystem.pricing.calculator;

import com.example.minifootballbookingsystem.common.time.TimeOfDay;
import com.example.minifootballbookingsystem.pitch.entity.PitchType;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Pure, deterministic booking price calculator (zero Spring/DB dependencies).
 *
 * <p>Converts {@code [startAt, endAt)} to local time using {@code zoneId}, splits across midnight
 * boundaries (supporting cross-day bookings and {@code 24:00} end times), detects overlapping rule
 * configurations, intersects with matching {@link PriceRuleSpec}s, and computes integer VND amounts:
 * {@code amount = pricePerHour * minutes / 60}.
 */
public final class PriceCalculator {

    private PriceCalculator() {
    }

    public static PriceQuote calculate(
        PitchType pitchType,
        Instant startAt,
        Instant endAt,
        ZoneId zoneId,
        List<PriceRuleSpec> rules
    ) {
        Objects.requireNonNull(pitchType, "pitchType không được null");
        Objects.requireNonNull(startAt, "startAt không được null");
        Objects.requireNonNull(endAt, "endAt không được null");
        Objects.requireNonNull(zoneId, "zoneId không được null");
        Objects.requireNonNull(rules, "rules không được null");

        if (!endAt.isAfter(startAt)) {
            throw new IllegalArgumentException("endAt phải sau startAt");
        }

        List<PriceRuleSpec> typeRules = rules.stream()
            .filter(r -> r.pitchType() == pitchType)
            .toList();

        verifyNoOverlaps(pitchType, typeRules);

        ZonedDateTime startZdt = startAt.atZone(zoneId);
        ZonedDateTime endZdt = endAt.atZone(zoneId);
        if (startZdt.getSecond() != 0 || startZdt.getNano() != 0
            || endZdt.getSecond() != 0 || endZdt.getNano() != 0) {
            throw new IllegalArgumentException("Thời điểm bắt đầu và kết thúc phải chẵn phút");
        }

        List<PriceSegment> segments = new ArrayList<>();
        List<TimeGap> missing = new ArrayList<>();

        LocalDate currentDate = startZdt.toLocalDate();
        boolean firstDay = true;

        while (true) {
            TimeOfDay dayStart = firstDay
                ? TimeOfDay.fromLocalTime(startZdt.toLocalTime())
                : TimeOfDay.MIDNIGHT;

            Instant nextMidnight = currentDate.plusDays(1).atStartOfDay(zoneId).toInstant();
            boolean reachesOrCrossesMidnight = !endAt.isBefore(nextMidnight);
            TimeOfDay dayEnd = reachesOrCrossesMidnight
                ? TimeOfDay.END_OF_DAY
                : TimeOfDay.fromLocalTime(endZdt.toLocalTime());

            int weekday = currentDate.getDayOfWeek().getValue(); // 1 = Monday .. 7 = Sunday
            evaluateDayWindow(weekday, dayStart, dayEnd, typeRules, segments, missing);

            if (!endAt.isAfter(nextMidnight)) {
                break;
            }
            currentDate = currentDate.plusDays(1);
            firstDay = false;
        }

        if (!missing.isEmpty()) {
            throw new PriceNotAvailableException(missing);
        }

        long totalLong = 0L;
        for (PriceSegment segment : segments) {
            totalLong += segment.amount();
        }
        return new PriceQuote(Math.toIntExact(totalLong), segments);
    }

    private static void evaluateDayWindow(
        int weekday,
        TimeOfDay dayStart,
        TimeOfDay dayEnd,
        List<PriceRuleSpec> typeRules,
        List<PriceSegment> segments,
        List<TimeGap> missing
    ) {
        List<PriceRuleSpec> matching = typeRules.stream()
            .filter(r -> r.weekdays().contains(weekday))
            .filter(r -> r.startTime().isBefore(dayEnd) && r.endTime().isAfter(dayStart))
            .sorted(Comparator.comparing(PriceRuleSpec::startTime))
            .toList();

        TimeOfDay cursor = dayStart;
        for (PriceRuleSpec rule : matching) {
            TimeOfDay segStart = TimeOfDay.max(cursor, rule.startTime());
            TimeOfDay segEnd = TimeOfDay.min(dayEnd, rule.endTime());

            if (cursor.isBefore(segStart)) {
                missing.add(new TimeGap(cursor, segStart));
            }

            if (segStart.isBefore(segEnd)) {
                int minutes = segStart.minutesUntil(segEnd);
                long numerator = (long) rule.pricePerHour() * minutes;
                if (numerator % 60L != 0L) {
                    throw new IllegalArgumentException(
                        "Tiền không chia hết thành số nguyên VND (giá="
                            + rule.pricePerHour() + ", phút=" + minutes + ")"
                    );
                }
                int amount = Math.toIntExact(numerator / 60L);
                segments.add(new PriceSegment(
                    segStart,
                    segEnd,
                    minutes,
                    rule.pricePerHour(),
                    rule.label(),
                    amount
                ));
                cursor = segEnd;
            }
        }

        if (cursor.isBefore(dayEnd)) {
            missing.add(new TimeGap(cursor, dayEnd));
        }
    }

    static void verifyNoOverlaps(PitchType pitchType, List<PriceRuleSpec> typeRules) {
        for (int i = 0; i < typeRules.size(); i++) {
            PriceRuleSpec a = typeRules.get(i);
            for (int j = i + 1; j < typeRules.size(); j++) {
                PriceRuleSpec b = typeRules.get(j);
                if (a.overlapsWith(b)) {
                    throw new PriceConfigurationException(
                        "Phát hiện cấu hình bảng giá bị chồng chéo cho loại sân " + pitchType
                            + " giữa khung " + a.startTime() + "–" + a.endTime()
                            + " và " + b.startTime() + "–" + b.endTime()
                    );
                }
            }
        }
    }
}
