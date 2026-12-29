package com.example.minifootballbookingsystem.booking.calculator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.minifootballbookingsystem.common.time.TimeOfDay;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * Pure JUnit 5 unit tests for {@link SlotCalculator} (zero Spring/DB).
 */
class SlotCalculatorTest {

    private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final ZoneId NY = ZoneId.of("America/New_York");
    private static final LocalDate MONDAY = LocalDate.of(2026, 12, 28);
    private static final Instant VERY_EARLY = Instant.parse("2020-01-01T00:00:00Z");

    private static Instant at(LocalDate date, ZoneId zone, int hour, int minute) {
        if (hour == 24 && minute == 0) {
            return date.plusDays(1).atStartOfDay(zone).toInstant();
        }
        return date.atTime(hour, minute).atZone(zone).toInstant();
    }

    private static DailyOpening opening(String open, String close) {
        return new DailyOpening(TimeOfDay.parse(open), TimeOfDay.parse(close));
    }

    private static BusyInterval busy(LocalDate date, ZoneId zone, int startH, int startM, int endH, int endM) {
        return new BusyInterval(at(date, zone, startH, startM), at(date, zone, endH, endM));
    }

    @Test
    void basicFullDay60MinStep30Returns35SlotsFrom0600To2300() {
        List<TimeSlot> slots = SlotCalculator.calculate(
            MONDAY,
            VN,
            opening("06:00", "24:00"),
            List.of(),
            60,
            30,
            VERY_EARLY
        );

        assertThat(slots).hasSize(35);
        assertThat(slots.getFirst()).isEqualTo(new TimeSlot(at(MONDAY, VN, 6, 0), at(MONDAY, VN, 7, 0)));
        assertThat(slots.getLast()).isEqualTo(new TimeSlot(at(MONDAY, VN, 23, 0), at(MONDAY, VN, 24, 0)));
    }

    @Test
    void duration90And120EndAt2230And2200Respectively() {
        DailyOpening full = opening("06:00", "24:00");

        List<TimeSlot> slots90 = SlotCalculator.calculate(MONDAY, VN, full, List.of(), 90, 30, VERY_EARLY);
        assertThat(slots90).hasSize(34);
        assertThat(slots90.getLast()).isEqualTo(new TimeSlot(at(MONDAY, VN, 22, 30), at(MONDAY, VN, 24, 0)));

        List<TimeSlot> slots120 = SlotCalculator.calculate(MONDAY, VN, full, List.of(), 120, 30, VERY_EARLY);
        assertThat(slots120).hasSize(33);
        assertThat(slots120.getLast()).isEqualTo(new TimeSlot(at(MONDAY, VN, 22, 0), at(MONDAY, VN, 24, 0)));
    }

    @Test
    void singleBooking1800To1930AllowsTouchingAndBlocksOverlapping() {
        List<BusyInterval> busyList = List.of(busy(MONDAY, VN, 18, 0, 19, 30));

        List<TimeSlot> slots = SlotCalculator.calculate(
            MONDAY,
            VN,
            opening("06:00", "24:00"),
            busyList,
            60,
            30,
            VERY_EARLY
        );

        List<Instant> starts = slots.stream().map(TimeSlot::start).toList();
        assertThat(starts).contains(at(MONDAY, VN, 17, 0), at(MONDAY, VN, 19, 30));
        assertThat(starts).doesNotContain(
            at(MONDAY, VN, 17, 30),
            at(MONDAY, VN, 18, 0),
            at(MONDAY, VN, 18, 30),
            at(MONDAY, VN, 19, 0)
        );
    }

    @Test
    void touchingOnBothSidesAllowedWhileOneMinuteOverlapBlocked() {
        // Exact gap [10:00, 11:00) between two bookings -> 10:00..11:00 (duration 60) is allowed
        List<BusyInterval> exactGap = List.of(
            busy(MONDAY, VN, 8, 0, 10, 0),
            busy(MONDAY, VN, 11, 0, 13, 0)
        );
        List<TimeSlot> allowed = SlotCalculator.calculate(
            MONDAY, VN, opening("08:00", "13:00"), exactGap, 60, 15, VERY_EARLY
        );
        assertThat(allowed).containsExactly(new TimeSlot(at(MONDAY, VN, 10, 0), at(MONDAY, VN, 11, 0)));

        // Right busy starts 1 minute earlier (10:59) -> blocks 10:00..11:00 by 1-minute overlap
        List<BusyInterval> overlapRight = List.of(
            busy(MONDAY, VN, 8, 0, 10, 0),
            busy(MONDAY, VN, 10, 59, 13, 0)
        );
        assertThat(SlotCalculator.calculate(
            MONDAY, VN, opening("08:00", "13:00"), overlapRight, 60, 15, VERY_EARLY
        )).isEmpty();

        // Left busy ends 1 minute later (10:01) -> blocks 10:00..11:00 by 1-minute overlap
        List<BusyInterval> overlapLeft = List.of(
            busy(MONDAY, VN, 8, 0, 10, 1),
            busy(MONDAY, VN, 11, 0, 13, 0)
        );
        assertThat(SlotCalculator.calculate(
            MONDAY, VN, opening("08:00", "13:00"), overlapLeft, 60, 15, VERY_EARLY
        )).isEmpty();
    }

    @Test
    void closuresAndUnsortedOverlappingDuplicateBusyProduceSameResultAsMerged() {
        List<BusyInterval> rawUnsorted = List.of(
            busy(MONDAY, VN, 14, 0, 16, 0),
            busy(MONDAY, VN, 9, 0, 11, 0),
            busy(MONDAY, VN, 9, 0, 11, 0),   // duplicate
            busy(MONDAY, VN, 10, 0, 12, 30),  // overlaps previous booking (e.g. closure)
            busy(MONDAY, VN, 15, 30, 17, 0),  // overlaps 14:00-16:00
            busy(MONDAY, VN, 17, 0, 18, 0)    // adjacent to 15:30-17:00
        );
        List<BusyInterval> preMerged = List.of(
            busy(MONDAY, VN, 9, 0, 12, 30),
            busy(MONDAY, VN, 14, 0, 18, 0)
        );

        List<TimeSlot> fromRaw = SlotCalculator.calculate(
            MONDAY, VN, opening("08:00", "20:00"), rawUnsorted, 60, 30, VERY_EARLY
        );
        List<TimeSlot> fromMerged = SlotCalculator.calculate(
            MONDAY, VN, opening("08:00", "20:00"), preMerged, 60, 30, VERY_EARLY
        );

        assertThat(fromRaw).isEqualTo(fromMerged);
        assertThat(fromRaw.stream().map(TimeSlot::start).toList()).containsExactly(
            at(MONDAY, VN, 8, 0),
            at(MONDAY, VN, 12, 30),
            at(MONDAY, VN, 13, 0),
            at(MONDAY, VN, 18, 0),
            at(MONDAY, VN, 18, 30),
            at(MONDAY, VN, 19, 0)
        );
    }

    @Test
    void closedDayAndDurationExceedingGapOrOpeningReturnEmptyOrFilter() {
        // Closed day (opening == null)
        assertThat(SlotCalculator.calculate(MONDAY, VN, null, List.of(), 60, 30, VERY_EARLY)).isEmpty();

        // Duration larger than gap (60-minute gap between 09:00 and 10:00 with duration 90)
        List<BusyInterval> narrowGap = List.of(
            busy(MONDAY, VN, 8, 0, 9, 0),
            busy(MONDAY, VN, 10, 0, 12, 0)
        );
        List<TimeSlot> gapFiltered = SlotCalculator.calculate(
            MONDAY, VN, opening("08:00", "14:00"), narrowGap, 90, 30, VERY_EARLY
        );
        assertThat(gapFiltered).containsExactly(
            new TimeSlot(at(MONDAY, VN, 12, 0), at(MONDAY, VN, 13, 30)),
            new TimeSlot(at(MONDAY, VN, 12, 30), at(MONDAY, VN, 14, 0))
        );

        // Duration larger than entire opening window (60-minute opening with duration 90)
        assertThat(SlotCalculator.calculate(
            MONDAY, VN, opening("08:00", "09:00"), List.of(), 90, 30, VERY_EARLY
        )).isEmpty();
    }

    @Test
    void earliestStartAndLatestStartExclusiveFilterBoundariesAccurately() {
        DailyOpening open = opening("06:00", "24:00");

        // earliestStart == 18:00 -> keeps 18:00, excludes 17:30
        Instant earliest = at(MONDAY, VN, 18, 0);
        Instant latestExclusive = at(MONDAY, VN, 20, 0);
        List<TimeSlot> bounded = SlotCalculator.calculate(
            MONDAY, VN, open, List.of(), 60, 30, earliest, latestExclusive
        );
        assertThat(bounded.stream().map(TimeSlot::start).toList()).containsExactly(
            at(MONDAY, VN, 18, 0),
            at(MONDAY, VN, 18, 30),
            at(MONDAY, VN, 19, 0),
            at(MONDAY, VN, 19, 30)
        );

        // earliestStart after close -> empty
        assertThat(SlotCalculator.calculate(
            MONDAY, VN, open, List.of(), 60, 30, at(MONDAY.plusDays(1), VN, 1, 0), null
        )).isEmpty();

        // latestStartExclusive <= earliestStart -> empty
        assertThat(SlotCalculator.calculate(
            MONDAY, VN, open, List.of(), 60, 30, earliest, earliest
        )).isEmpty();
    }

    @Test
    void closing2400AndOpening0000BoundariesHandledLosslessly() {
        // Opening 00:00 -> 24:00, step 60, duration 60 -> 24 exact hourly slots [00:00..24:00)
        List<TimeSlot> allDay = SlotCalculator.calculate(
            MONDAY, VN, opening("00:00", "24:00"), List.of(), 60, 60, VERY_EARLY
        );
        assertThat(allDay).hasSize(24);
        assertThat(allDay.getFirst()).isEqualTo(new TimeSlot(
            MONDAY.atStartOfDay(VN).toInstant(),
            at(MONDAY, VN, 1, 0)
        ));
        assertThat(allDay.getLast()).isEqualTo(new TimeSlot(
            at(MONDAY, VN, 23, 0),
            MONDAY.plusDays(1).atStartOfDay(VN).toInstant()
        ));

        // Step 30, duration 60, closing 24:00 -> 23:00-24:00 valid, 23:30 not valid
        List<TimeSlot> step30 = SlotCalculator.calculate(
            MONDAY, VN, opening("22:00", "24:00"), List.of(), 60, 30, VERY_EARLY
        );
        assertThat(step30.stream().map(TimeSlot::start).toList()).containsExactly(
            at(MONDAY, VN, 22, 0),
            at(MONDAY, VN, 22, 30),
            at(MONDAY, VN, 23, 0)
        );
        assertThat(step30.getLast().end()).isEqualTo(MONDAY.plusDays(1).atStartOfDay(VN).toInstant());
    }

    @Test
    void step15AndStep60GridsWorkAndOffGridOpenTimeThrowsIllegalArgumentException() {
        List<TimeSlot> step15 = SlotCalculator.calculate(
            MONDAY, VN, opening("08:00", "10:00"), List.of(), 60, 15, VERY_EARLY
        );
        // Starts: 08:00, 08:15, 08:30, 08:45, 09:00 -> 5 slots
        assertThat(step15).hasSize(5);
        assertThat(step15.get(1).start()).isEqualTo(at(MONDAY, VN, 8, 15));

        List<TimeSlot> step60 = SlotCalculator.calculate(
            MONDAY, VN, opening("08:00", "12:00"), List.of(), 60, 60, VERY_EARLY
        );
        assertThat(step60).hasSize(4);
        assertThat(step60.get(0).start()).isEqualTo(at(MONDAY, VN, 8, 0));
        assertThat(step60.get(3).start()).isEqualTo(at(MONDAY, VN, 11, 0));

        // Open time 06:15 is not aligned with stepMin = 30 -> IllegalArgumentException
        assertThatThrownBy(() -> SlotCalculator.calculate(
            MONDAY, VN, opening("06:15", "22:00"), List.of(), 60, 30, VERY_EARLY
        ))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("06:15");
    }

    @Test
    void timezoneConversionSupportsVietnamAndAmericaNewYork() {
        // Vietnam (+07:00): 11:00Z..12:30Z == 18:00..19:30 local
        List<BusyInterval> vnBusyUtc = List.of(
            new BusyInterval(Instant.parse("2026-12-28T11:00:00Z"), Instant.parse("2026-12-28T12:30:00Z"))
        );
        List<TimeSlot> vnSlots = SlotCalculator.calculate(
            MONDAY, VN, opening("16:00", "22:00"), vnBusyUtc, 60, 30, VERY_EARLY
        );
        assertThat(vnSlots.stream().map(TimeSlot::start).toList()).contains(
            at(MONDAY, VN, 17, 0),
            at(MONDAY, VN, 19, 30)
        );
        assertThat(vnSlots.stream().map(TimeSlot::start).toList()).doesNotContain(
            at(MONDAY, VN, 17, 30),
            at(MONDAY, VN, 18, 0),
            at(MONDAY, VN, 18, 30),
            at(MONDAY, VN, 19, 0)
        );

        // America/New_York (-05:00 in December): 2026-12-28T23:00Z..2026-12-29T00:30Z == 18:00..19:30 local
        List<BusyInterval> nyBusyUtc = List.of(
            new BusyInterval(Instant.parse("2026-12-28T23:00:00Z"), Instant.parse("2026-12-29T00:30:00Z"))
        );
        List<TimeSlot> nySlots = SlotCalculator.calculate(
            MONDAY, NY, opening("16:00", "22:00"), nyBusyUtc, 60, 30, VERY_EARLY
        );
        assertThat(nySlots.stream().map(TimeSlot::start).toList()).contains(
            at(MONDAY, NY, 17, 0),
            at(MONDAY, NY, 19, 30)
        );
        assertThat(nySlots.stream().map(TimeSlot::start).toList()).doesNotContain(
            at(MONDAY, NY, 17, 30),
            at(MONDAY, NY, 18, 0),
            at(MONDAY, NY, 18, 30),
            at(MONDAY, NY, 19, 0)
        );
    }

    @Test
    void busyIntervalsPartiallyOrFullyOutsideDayStillBlockIntersectingPart() {
        List<BusyInterval> busyList = List.of(
            // Completely before today
            busy(MONDAY.minusDays(2), VN, 10, 0, 12, 0),
            // Overnight from yesterday ending at 00:30 today
            new BusyInterval(at(MONDAY.minusDays(1), VN, 23, 0), at(MONDAY, VN, 0, 30)),
            // Starts today 23:30 and ends tomorrow 01:00
            new BusyInterval(at(MONDAY, VN, 23, 30), at(MONDAY.plusDays(1), VN, 1, 0)),
            // Completely after today
            busy(MONDAY.plusDays(2), VN, 18, 0, 20, 0)
        );

        List<TimeSlot> slots = SlotCalculator.calculate(
            MONDAY, VN, opening("00:00", "24:00"), busyList, 60, 30, VERY_EARLY
        );

        assertThat(slots.getFirst()).isEqualTo(new TimeSlot(at(MONDAY, VN, 0, 30), at(MONDAY, VN, 1, 30)));
        assertThat(slots.getLast()).isEqualTo(new TimeSlot(at(MONDAY, VN, 22, 30), at(MONDAY, VN, 23, 30)));
        assertThat(slots.stream().map(TimeSlot::start).toList()).doesNotContain(
            at(MONDAY, VN, 0, 0),
            at(MONDAY, VN, 23, 0)
        );
    }

    @Test
    void doesNotMutateInputBusyListAndReturnsSortedUniqueSlots() {
        List<BusyInterval> mutableBusy = new ArrayList<>(List.of(
            busy(MONDAY, VN, 18, 0, 19, 30),
            busy(MONDAY, VN, 9, 0, 10, 0),
            busy(MONDAY, VN, 14, 0, 15, 0)
        ));
        List<BusyInterval> snapshot = List.copyOf(mutableBusy);

        List<TimeSlot> slots = SlotCalculator.calculate(
            MONDAY, VN, opening("06:00", "24:00"), mutableBusy, 60, 30, VERY_EARLY
        );

        // Input list must remain untouched in exact original order
        assertThat(mutableBusy).isEqualTo(snapshot);

        // Output must be strictly sorted ascending with zero duplicates
        for (int i = 1; i < slots.size(); i++) {
            assertThat(slots.get(i).start()).isAfter(slots.get(i - 1).start());
        }
        assertThat(slots.stream().distinct().count()).isEqualTo(slots.size());
    }

    @Test
    void propertyBasedRandomized500CasesMatchNaiveReferenceImplementation() {
        Random rng = new Random(20261228L);
        int[] allowedSteps = {15, 30, 60};
        ZoneId[] zones = {VN, NY};

        for (int trial = 0; trial < 500; trial++) {
            ZoneId zone = zones[rng.nextInt(zones.length)];
            LocalDate date = MONDAY.plusDays(rng.nextInt(30) - 10);
            int stepMin = allowedSteps[rng.nextInt(allowedSteps.length)];
            int durationMin = stepMin * (1 + rng.nextInt(4)); // 1..4 steps

            DailyOpening open = null;
            if (rng.nextInt(10) != 0) { // 10% closed days
                int totalSteps = (24 * 60) / stepMin;
                int openStep = rng.nextInt(totalSteps);
                int closeStep = openStep + 1 + rng.nextInt(totalSteps - openStep);
                open = new DailyOpening(
                    TimeOfDay.ofMinutes(openStep * stepMin),
                    TimeOfDay.ofMinutes(closeStep * stepMin)
                );
            }

            int busyCount = rng.nextInt(25);
            List<BusyInterval> busyList = new ArrayList<>(busyCount);
            Instant dayOrigin = date.atStartOfDay(zone).toInstant();
            for (int b = 0; b < busyCount; b++) {
                // Span from -180m before midnight to +180m after end of day, random minute precision
                int startOffset = rng.nextInt(24 * 60 + 360) - 180;
                int length = 1 + rng.nextInt(240);
                Instant bStart = dayOrigin.plusSeconds(startOffset * 60L);
                Instant bEnd = bStart.plusSeconds(length * 60L);
                busyList.add(new BusyInterval(bStart, bEnd));
            }
            Collections.shuffle(busyList, rng);

            int earliestOffset = rng.nextInt(24 * 60 + 240) - 120;
            Instant earliest = dayOrigin.plusSeconds(earliestOffset * 60L);

            Instant latestExclusive = null;
            if (rng.nextBoolean()) {
                int latestOffset = rng.nextInt(24 * 60 + 240) - 60;
                latestExclusive = dayOrigin.plusSeconds(latestOffset * 60L);
            }

            List<TimeSlot> actual = SlotCalculator.calculate(
                date, zone, open, busyList, durationMin, stepMin, earliest, latestExclusive
            );
            List<TimeSlot> expected = naiveReferenceCalculate(
                date, zone, open, busyList, durationMin, stepMin, earliest, latestExclusive
            );

            assertThat(actual)
                .as("Mismatch on trial %d (date=%s, zone=%s, step=%d, dur=%d, open=%s)",
                    trial, date, zone, stepMin, durationMin, open)
                .isEqualTo(expected);
        }

        // Light sanity run for 30 pitches x 100 busy intervals each
        List<BusyInterval> denseBusy = new ArrayList<>(100);
        for (int i = 0; i < 100; i++) {
            int startMin = 6 * 60 + (i * 11) % (17 * 60);
            denseBusy.add(new BusyInterval(
                at(MONDAY, VN, startMin / 60, startMin % 60),
                at(MONDAY, VN, startMin / 60, startMin % 60).plusSeconds(45 * 60L)
            ));
        }
        DailyOpening fullDay = opening("06:00", "24:00");
        for (int pitch = 0; pitch < 30; pitch++) {
            assertThat(SlotCalculator.calculate(MONDAY, VN, fullDay, denseBusy, 60, 30, VERY_EARLY)).isNotNull();
        }
    }

    @Test
    void invalidInputsThrowIllegalArgumentException() {
        DailyOpening validOpen = opening("06:00", "22:00");

        // duration <= 0
        assertThatThrownBy(() -> SlotCalculator.calculate(MONDAY, VN, validOpen, List.of(), 0, 30, VERY_EARLY))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SlotCalculator.calculate(MONDAY, VN, validOpen, List.of(), -60, 30, VERY_EARLY))
            .isInstanceOf(IllegalArgumentException.class);

        // duration not divisible by stepMin
        assertThatThrownBy(() -> SlotCalculator.calculate(MONDAY, VN, validOpen, List.of(), 45, 30, VERY_EARLY))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SlotCalculator.calculate(MONDAY, VN, validOpen, List.of(), 90, 60, VERY_EARLY))
            .isInstanceOf(IllegalArgumentException.class);

        // invalid stepMin
        assertThatThrownBy(() -> SlotCalculator.calculate(MONDAY, VN, validOpen, List.of(), 60, 20, VERY_EARLY))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SlotCalculator.calculate(MONDAY, VN, validOpen, List.of(), 60, 0, VERY_EARLY))
            .isInstanceOf(IllegalArgumentException.class);

        // Invalid DailyOpening (close <= open, open == 24:00, null)
        assertThatThrownBy(() -> opening("18:00", "18:00")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> opening("19:00", "18:00")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> opening("24:00", "24:00")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DailyOpening(null, TimeOfDay.of(22, 0)))
            .isInstanceOf(IllegalArgumentException.class);

        // Invalid BusyInterval (end <= start, null)
        Instant t = at(MONDAY, VN, 10, 0);
        assertThatThrownBy(() -> new BusyInterval(t, t)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new BusyInterval(t.plusSeconds(60), t)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new BusyInterval(null, t)).isInstanceOf(IllegalArgumentException.class);

        // Null elements / arguments
        assertThatThrownBy(() -> SlotCalculator.calculate(
            MONDAY, VN, validOpen, Arrays.asList((BusyInterval) null), 60, 30, VERY_EARLY
        )).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SlotCalculator.calculate(null, VN, validOpen, List.of(), 60, 30, VERY_EARLY))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SlotCalculator.calculate(MONDAY, null, validOpen, List.of(), 60, 30, VERY_EARLY))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SlotCalculator.calculate(MONDAY, VN, validOpen, null, 60, 30, VERY_EARLY))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SlotCalculator.calculate(MONDAY, VN, validOpen, List.of(), 60, 30, null))
            .isInstanceOf(IllegalArgumentException.class);
    }

    /**
     * Naive O(C * M) reference implementation checking every candidate against every busy interval.
     */
    private static List<TimeSlot> naiveReferenceCalculate(
        LocalDate date,
        ZoneId zone,
        DailyOpening opening,
        List<BusyInterval> busy,
        int durationMin,
        int stepMin,
        Instant earliestStart,
        Instant latestStartExclusive
    ) {
        if (opening == null) {
            return List.of();
        }
        ZonedDateTime openZdt = date.atTime(opening.openTime().hour(), opening.openTime().minute()).atZone(zone);
        Instant closeInstant = opening.closeTime().isEndOfDay()
            ? date.plusDays(1).atStartOfDay(zone).toInstant()
            : date.atTime(opening.closeTime().hour(), opening.closeTime().minute()).atZone(zone).toInstant();

        List<TimeSlot> out = new ArrayList<>();
        for (int k = 0; ; k++) {
            ZonedDateTime startZdt = openZdt.plusMinutes((long) k * stepMin);
            Instant start = startZdt.toInstant();
            Instant end = startZdt.plusMinutes(durationMin).toInstant();
            if (end.isAfter(closeInstant)) {
                break;
            }
            if (start.isBefore(earliestStart)) {
                continue;
            }
            if (latestStartExclusive != null && !start.isBefore(latestStartExclusive)) {
                continue;
            }
            boolean conflict = false;
            for (BusyInterval b : busy) {
                if (start.isBefore(b.end()) && b.start().isBefore(end)) {
                    conflict = true;
                    break;
                }
            }
            if (!conflict) {
                out.add(new TimeSlot(start, end));
            }
        }
        return out;
    }
}

