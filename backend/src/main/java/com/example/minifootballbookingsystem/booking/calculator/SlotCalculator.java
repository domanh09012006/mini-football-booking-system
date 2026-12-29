package com.example.minifootballbookingsystem.booking.calculator;

import com.example.minifootballbookingsystem.common.time.TimeOfDay;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * Pure, deterministic availability slot calculator (zero Spring/JPA/DB dependencies).
 *
 * <p>Computes all valid half-open booking slots {@code [start, end)} for one pitch on one local
 * calendar date inside {@code zone}:
 * <ul>
 *   <li>Uses {@code java.time} local calendar boundaries so {@code 24:00} maps strictly to
 *       {@code 00:00} of {@code date.plusDays(1)} in {@code zone} (never {@code 23:59}).</li>
 *   <li>Requires {@code openTime} to lie on the {@code stepMin} grid ({@code 15}, {@code 30}, or
 *       {@code 60}); otherwise throws {@link IllegalArgumentException}.</li>
 *   <li>Treats busy intervals (bookings + closures) as half-open {@code [start, end)}:
 *       touching boundaries ({@code end == busyStart} or {@code start == busyEnd}) are valid.</li>
 *   <li>Does not mutate the caller's {@code busy} list; sorts and merges intersecting/adjacent
 *       busy intervals once and performs a linear sweep over candidate starts:
 *       {@code O(M log M + C)}.</li>
 * </ul>
 */
public final class SlotCalculator {

    private static final Set<Integer> ALLOWED_STEPS = Set.of(15, 30, 60);

    private SlotCalculator() {
    }

    /**
     * Convenience overload without an upper bound on candidate start times.
     */
    public static List<TimeSlot> calculate(
        LocalDate date,
        ZoneId zone,
        DailyOpening opening,
        List<BusyInterval> busy,
        int durationMin,
        int stepMin,
        Instant earliestStart
    ) {
        return calculate(date, zone, opening, busy, durationMin, stepMin, earliestStart, null);
    }

    /**
     * Calculates all available booking slots ordered ascending by start instant.
     *
     * @param date local calendar date in {@code zone}
     * @param zone venue time zone
     * @param opening daily opening window, or {@code null} when the venue is closed all day
     * @param busy busy intervals {@code [start, end)} (bookings and closures); never mutated
     * @param durationMin booking duration in minutes (positive multiple of {@code stepMin})
     * @param stepMin slot grid step in minutes ({@code 15}, {@code 30}, or {@code 60})
     * @param earliestStart inclusive lower bound for slot start instants
     * @param latestStartExclusive optional exclusive upper bound for slot start instants
     * @return immutable list of available {@link TimeSlot}s sorted ascending
     * @throws IllegalArgumentException if any input violates calculator invariants
     */
    public static List<TimeSlot> calculate(
        LocalDate date,
        ZoneId zone,
        DailyOpening opening,
        List<BusyInterval> busy,
        int durationMin,
        int stepMin,
        Instant earliestStart,
        Instant latestStartExclusive
    ) {
        validateCommonInputs(date, zone, busy, durationMin, stepMin, earliestStart);

        if (opening == null) {
            return List.of();
        }

        if (!opening.openTime().isMultipleOf(stepMin)) {
            throw new IllegalArgumentException(
                "Giờ mở cửa (" + opening.openTime() + ") phải là bội số của bước khung giờ (" + stepMin + " phút)"
            );
        }

        ZonedDateTime openZdt = toZonedDateTime(date, opening.openTime(), zone);
        ZonedDateTime closeZdt = toZonedDateTime(date, opening.closeTime(), zone);
        Instant openInstant = openZdt.toInstant();
        Instant closeInstant = closeZdt.toInstant();

        List<BusyInterval> mergedBusy = filterAndMerge(busy, openInstant, closeInstant);

        List<TimeSlot> result = new ArrayList<>();
        int busyIdx = 0;

        for (int k = 0; ; k++) {
            ZonedDateTime candStartZdt = openZdt.plusMinutes((long) k * stepMin);
            ZonedDateTime candEndZdt = candStartZdt.plusMinutes(durationMin);
            Instant start = candStartZdt.toInstant();
            Instant end = candEndZdt.toInstant();

            if (end.isAfter(closeInstant)) {
                break;
            }
            if (latestStartExclusive != null && !start.isBefore(latestStartExclusive)) {
                break;
            }
            if (start.isBefore(earliestStart)) {
                continue;
            }

            while (busyIdx < mergedBusy.size() && !mergedBusy.get(busyIdx).end().isAfter(start)) {
                busyIdx++;
            }

            boolean overlaps = busyIdx < mergedBusy.size() && mergedBusy.get(busyIdx).start().isBefore(end);
            if (!overlaps) {
                result.add(new TimeSlot(start, end));
            }
        }

        return List.copyOf(result);
    }

    private static void validateCommonInputs(
        LocalDate date,
        ZoneId zone,
        List<BusyInterval> busy,
        int durationMin,
        int stepMin,
        Instant earliestStart
    ) {
        if (date == null) {
            throw new IllegalArgumentException("Ngày (date) không được null");
        }
        if (zone == null) {
            throw new IllegalArgumentException("Múi giờ (zone) không được null");
        }
        if (busy == null) {
            throw new IllegalArgumentException("Danh sách khoảng bận (busy) không được null");
        }
        if (earliestStart == null) {
            throw new IllegalArgumentException("Mốc bắt đầu sớm nhất (earliestStart) không được null");
        }
        if (!ALLOWED_STEPS.contains(stepMin)) {
            throw new IllegalArgumentException(
                "Bước khung giờ (stepMin) chỉ chấp nhận 15, 30 hoặc 60 phút (nhận: " + stepMin + ")"
            );
        }
        if (durationMin <= 0) {
            throw new IllegalArgumentException(
                "Thời lượng (durationMin) phải lớn hơn 0 (nhận: " + durationMin + ")"
            );
        }
        if (durationMin % stepMin != 0) {
            throw new IllegalArgumentException(
                "Thời lượng (" + durationMin + " phút) phải là bội số của bước khung giờ (" + stepMin + " phút)"
            );
        }
        for (BusyInterval interval : busy) {
            if (interval == null) {
                throw new IllegalArgumentException("Danh sách khoảng bận không được chứa phần tử null");
            }
        }
    }

    private static ZonedDateTime toZonedDateTime(LocalDate date, TimeOfDay time, ZoneId zone) {
        if (time.isEndOfDay()) {
            return date.plusDays(1).atStartOfDay(zone);
        }
        return date.atTime(time.hour(), time.minute()).atZone(zone);
    }

    private static List<BusyInterval> filterAndMerge(
        List<BusyInterval> busy,
        Instant openInstant,
        Instant closeInstant
    ) {
        List<BusyInterval> relevant = new ArrayList<>();
        for (BusyInterval interval : busy) {
            if (interval.start().isBefore(closeInstant) && interval.end().isAfter(openInstant)) {
                relevant.add(interval);
            }
        }
        if (relevant.isEmpty()) {
            return List.of();
        }

        relevant.sort(Comparator.comparing(BusyInterval::start).thenComparing(BusyInterval::end));

        List<BusyInterval> merged = new ArrayList<>(relevant.size());
        Instant curStart = relevant.getFirst().start();
        Instant curEnd = relevant.getFirst().end();

        for (int i = 1; i < relevant.size(); i++) {
            BusyInterval next = relevant.get(i);
            if (!next.start().isAfter(curEnd)) {
                if (next.end().isAfter(curEnd)) {
                    curEnd = next.end();
                }
            } else {
                merged.add(new BusyInterval(curStart, curEnd));
                curStart = next.start();
                curEnd = next.end();
            }
        }
        merged.add(new BusyInterval(curStart, curEnd));
        return merged;
    }
}

