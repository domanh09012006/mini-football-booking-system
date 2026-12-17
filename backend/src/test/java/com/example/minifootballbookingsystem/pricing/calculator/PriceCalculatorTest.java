package com.example.minifootballbookingsystem.pricing.calculator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.minifootballbookingsystem.common.time.TimeOfDay;
import com.example.minifootballbookingsystem.pitch.entity.PitchType;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Pure JUnit 5 unit tests for {@link PriceCalculator} and {@link PriceCoverage} (zero Spring/DB).
 */
class PriceCalculatorTest {

    private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

    // 2026-12-14 is Monday (weekday = 1), 2026-12-18 is Friday (5), 2026-12-19 is Saturday (6), 2026-12-20 is Sunday (7)
    private static Instant vnInstant(int year, int month, int day, int hour, int minute) {
        return LocalDate.of(year, month, day).atTime(hour, minute).atZone(VN).toInstant();
    }

    private static PriceRuleSpec rule(
        long id,
        PitchType type,
        Set<Integer> weekdays,
        String start,
        String end,
        int pricePerHour,
        String label
    ) {
        return new PriceRuleSpec(id, type, weekdays, TimeOfDay.parse(start), TimeOfDay.parse(end), pricePerHour, label);
    }

    @Test
    void singleWindow90MinutesReturnsExactPrice() {
        List<PriceRuleSpec> rules = List.of(
            rule(1, PitchType.FIVE, Set.of(1, 2, 3, 4, 5), "17:00", "22:00", 500_000, "Giờ cao điểm")
        );

        PriceQuote quote = PriceCalculator.calculate(
            PitchType.FIVE,
            vnInstant(2026, 12, 14, 18, 0),
            vnInstant(2026, 12, 14, 19, 30),
            VN,
            rules
        );

        assertThat(quote.total()).isEqualTo(750_000);
        assertThat(quote.segments()).containsExactly(
            new PriceSegment(TimeOfDay.of(18, 0), TimeOfDay.of(19, 30), 90, 500_000, "Giờ cao điểm", 750_000)
        );
    }

    @Test
    void crossesBoundary1700SplitsIntoTwoSegments() {
        List<PriceRuleSpec> rules = List.of(
            rule(1, PitchType.FIVE, Set.of(1, 2, 3, 4, 5), "06:00", "17:00", 200_000, "Giờ thường"),
            rule(2, PitchType.FIVE, Set.of(1, 2, 3, 4, 5), "17:00", "22:00", 300_000, "Giờ cao điểm")
        );

        PriceQuote quote = PriceCalculator.calculate(
            PitchType.FIVE,
            vnInstant(2026, 12, 14, 16, 30),
            vnInstant(2026, 12, 14, 18, 0),
            VN,
            rules
        );

        // 30m @ 200k/h = 100k + 60m @ 300k/h = 300k -> 400k
        assertThat(quote.total()).isEqualTo(400_000);
        assertThat(quote.segments()).containsExactly(
            new PriceSegment(TimeOfDay.of(16, 30), TimeOfDay.of(17, 0), 30, 200_000, "Giờ thường", 100_000),
            new PriceSegment(TimeOfDay.of(17, 0), TimeOfDay.of(18, 0), 60, 300_000, "Giờ cao điểm", 300_000)
        );
    }

    @Test
    void endsExactlyAtBoundaryProducesSingleSegment() {
        List<PriceRuleSpec> rules = List.of(
            rule(1, PitchType.FIVE, Set.of(1, 2, 3, 4, 5), "06:00", "17:00", 200_000, "Giờ thường"),
            rule(2, PitchType.FIVE, Set.of(1, 2, 3, 4, 5), "17:00", "22:00", 300_000, "Giờ cao điểm")
        );

        PriceQuote quote = PriceCalculator.calculate(
            PitchType.FIVE,
            vnInstant(2026, 12, 14, 15, 30),
            vnInstant(2026, 12, 14, 17, 0),
            VN,
            rules
        );

        assertThat(quote.total()).isEqualTo(300_000);
        assertThat(quote.segments()).hasSize(1);
        assertThat(quote.segments().getFirst().from()).isEqualTo(TimeOfDay.of(15, 30));
        assertThat(quote.segments().getFirst().to()).isEqualTo(TimeOfDay.of(17, 0));
    }

    @Test
    void weekendUsesDifferentRuleThanWeekday() {
        List<PriceRuleSpec> rules = List.of(
            rule(1, PitchType.FIVE, Set.of(1, 2, 3, 4, 5), "06:00", "22:00", 300_000, "Ngày thường"),
            rule(2, PitchType.FIVE, Set.of(6, 7), "06:00", "22:00", 450_000, "Cuối tuần")
        );

        PriceQuote weekdayQuote = PriceCalculator.calculate(
            PitchType.FIVE,
            vnInstant(2026, 12, 18, 10, 0), // Friday
            vnInstant(2026, 12, 18, 11, 0),
            VN,
            rules
        );
        PriceQuote weekendQuote = PriceCalculator.calculate(
            PitchType.FIVE,
            vnInstant(2026, 12, 19, 10, 0), // Saturday
            vnInstant(2026, 12, 19, 11, 0),
            VN,
            rules
        );

        assertThat(weekdayQuote.total()).isEqualTo(300_000);
        assertThat(weekendQuote.total()).isEqualTo(450_000);
        assertThat(weekendQuote.segments().getFirst().label()).isEqualTo("Cuối tuần");
    }

    @Test
    void missingPriceThrowsPriceNotAvailableExceptionWithExactGaps() {
        List<PriceRuleSpec> rules = List.of(
            rule(1, PitchType.FIVE, Set.of(1), "06:00", "17:00", 300_000, "Giờ thường"),
            rule(2, PitchType.FIVE, Set.of(1), "18:00", "22:00", 500_000, "Cao điểm")
        );

        assertThatThrownBy(() -> PriceCalculator.calculate(
            PitchType.FIVE,
            vnInstant(2026, 12, 14, 16, 30),
            vnInstant(2026, 12, 14, 18, 30),
            VN,
            rules
        ))
            .isInstanceOf(PriceNotAvailableException.class)
            .satisfies(ex -> {
                PriceNotAvailableException pna = (PriceNotAvailableException) ex;
                assertThat(pna.getMissing()).containsExactly(
                    new TimeGap(TimeOfDay.of(17, 0), TimeOfDay.of(18, 0))
                );
            });
    }

    @Test
    void endOfDay2400RuleCovers2230To2400() {
        List<PriceRuleSpec> rules = List.of(
            rule(1, PitchType.SEVEN, Set.of(1, 2, 3, 4, 5), "22:00", "24:00", 600_000, "Giờ muộn")
        );

        Instant start = vnInstant(2026, 12, 14, 22, 30);
        Instant end = vnInstant(2026, 12, 15, 0, 0); // 24:00 of Dec 14

        PriceQuote quote = PriceCalculator.calculate(PitchType.SEVEN, start, end, VN, rules);

        assertThat(quote.total()).isEqualTo(900_000);
        assertThat(quote.segments()).containsExactly(
            new PriceSegment(TimeOfDay.of(22, 30), TimeOfDay.END_OF_DAY, 90, 600_000, "Giờ muộn", 900_000)
        );
    }

    @Test
    void overnightBookingCrossingMidnightUsesEachDaysWeekdayRule() {
        // Friday (5) 23:00 -> Saturday (6) 01:00
        List<PriceRuleSpec> rules = List.of(
            rule(1, PitchType.FIVE, Set.of(5), "22:00", "24:00", 300_000, "Đêm Thứ Sáu"),
            rule(2, PitchType.FIVE, Set.of(6), "00:00", "06:00", 400_000, "Rạng sáng Thứ Bảy")
        );

        PriceQuote quote = PriceCalculator.calculate(
            PitchType.FIVE,
            vnInstant(2026, 12, 18, 23, 0), // Friday 23:00
            vnInstant(2026, 12, 19, 1, 0),  // Saturday 01:00
            VN,
            rules
        );

        assertThat(quote.total()).isEqualTo(700_000);
        assertThat(quote.segments()).containsExactly(
            new PriceSegment(TimeOfDay.of(23, 0), TimeOfDay.END_OF_DAY, 60, 300_000, "Đêm Thứ Sáu", 300_000),
            new PriceSegment(TimeOfDay.MIDNIGHT, TimeOfDay.of(1, 0), 60, 400_000, "Rạng sáng Thứ Bảy", 400_000)
        );
    }

    @Test
    void usesOnlyRulesMatchingRequestedPitchType() {
        List<PriceRuleSpec> rules = List.of(
            rule(1, PitchType.FIVE, Set.of(1, 2, 3, 4, 5), "06:00", "24:00", 300_000, "Sân 5"),
            rule(2, PitchType.SEVEN, Set.of(1, 2, 3, 4, 5), "06:00", "24:00", 700_000, "Sân 7")
        );

        PriceQuote fiveQuote = PriceCalculator.calculate(
            PitchType.FIVE,
            vnInstant(2026, 12, 14, 18, 0),
            vnInstant(2026, 12, 14, 19, 0),
            VN,
            rules
        );
        assertThat(fiveQuote.total()).isEqualTo(300_000);

        assertThatThrownBy(() -> PriceCalculator.calculate(
            PitchType.ELEVEN,
            vnInstant(2026, 12, 14, 18, 0),
            vnInstant(2026, 12, 14, 19, 0),
            VN,
            rules
        )).isInstanceOf(PriceNotAvailableException.class);
    }

    @Test
    void overlappingRulesInInputThrowsPriceConfigurationException() {
        List<PriceRuleSpec> overlappingRules = List.of(
            rule(1, PitchType.FIVE, Set.of(1, 2), "06:00", "18:00", 300_000, "Rule A"),
            rule(2, PitchType.FIVE, Set.of(2, 3), "17:00", "22:00", 500_000, "Rule B")
        );

        assertThatThrownBy(() -> PriceCalculator.calculate(
            PitchType.FIVE,
            vnInstant(2026, 12, 14, 10, 0),
            vnInstant(2026, 12, 14, 11, 0),
            VN,
            overlappingRules
        )).isInstanceOf(PriceConfigurationException.class);
    }

    @Test
    void convertsUtcInstantToVietnamLocalTime() {
        List<PriceRuleSpec> rules = List.of(
            rule(1, PitchType.FIVE, Set.of(1), "06:00", "17:00", 300_000, "Giờ thường"),
            rule(2, PitchType.FIVE, Set.of(1), "17:00", "22:00", 500_000, "Giờ cao điểm")
        );

        // 11:00Z = 18:00 Asia/Ho_Chi_Minh (+07:00) on Monday 2026-12-14 -> peak hour 500k/h
        Instant startUtc = Instant.parse("2026-12-14T11:00:00Z");
        Instant endUtc = Instant.parse("2026-12-14T12:30:00Z");

        PriceQuote quote = PriceCalculator.calculate(PitchType.FIVE, startUtc, endUtc, VN, rules);

        assertThat(quote.total()).isEqualTo(750_000);
        assertThat(quote.segments().getFirst().from()).isEqualTo(TimeOfDay.of(18, 0));
        assertThat(quote.segments().getFirst().to()).isEqualTo(TimeOfDay.of(19, 30));
    }

    @Test
    void freePriceZeroIsSupported() {
        List<PriceRuleSpec> rules = List.of(
            rule(1, PitchType.FIVE, Set.of(1, 2, 3, 4, 5, 6, 7), "06:00", "24:00", 0, "Miễn phí cộng đồng")
        );

        PriceQuote quote = PriceCalculator.calculate(
            PitchType.FIVE,
            vnInstant(2026, 12, 14, 8, 0),
            vnInstant(2026, 12, 14, 9, 30),
            VN,
            rules
        );

        assertThat(quote.total()).isZero();
        assertThat(quote.segments()).hasSize(1);
        assertThat(quote.segments().getFirst().amount()).isZero();
    }

    @Test
    void propertyCheckDurationAndTotalAlwaysMatchSumOfSegments() {
        List<PriceRuleSpec> rules = List.of(
            rule(1, PitchType.FIVE, Set.of(1, 2, 3, 4, 5), "00:00", "06:00", 200_000, "Sáng sớm"),
            rule(2, PitchType.FIVE, Set.of(1, 2, 3, 4, 5), "06:00", "17:00", 300_000, "Giờ thường"),
            rule(3, PitchType.FIVE, Set.of(1, 2, 3, 4, 5), "17:00", "22:00", 500_000, "Cao điểm"),
            rule(4, PitchType.FIVE, Set.of(1, 2, 3, 4, 5), "22:00", "24:00", 360_000, "Giờ muộn"),
            rule(5, PitchType.FIVE, Set.of(6, 7), "00:00", "17:00", 400_000, "Cuối tuần thường"),
            rule(6, PitchType.FIVE, Set.of(6, 7), "17:00", "24:00", 600_000, "Cuối tuần tối")
        );

        int[] startHours = {5, 6, 16, 17, 21, 22, 23};
        int[] startMinutes = {0, 15, 30, 45};
        int[] durations = {15, 30, 45, 60, 75, 90, 120, 150, 180, 240};

        for (int dayOfMonth = 14; dayOfMonth <= 20; dayOfMonth++) {
            for (int hour : startHours) {
                for (int minute : startMinutes) {
                    Instant start = vnInstant(2026, 12, dayOfMonth, hour, minute);
                    for (int durationMin : durations) {
                        Instant end = start.plus(Duration.ofMinutes(durationMin));
                        PriceQuote quote = PriceCalculator.calculate(PitchType.FIVE, start, end, VN, rules);

                        int sumMinutes = quote.segments().stream().mapToInt(PriceSegment::minutes).sum();
                        int sumAmounts = quote.segments().stream().mapToInt(PriceSegment::amount).sum();

                        assertThat(sumMinutes).isEqualTo(durationMin);
                        assertThat(quote.total()).isEqualTo(sumAmounts);
                        assertThat(quote.total()).isGreaterThanOrEqualTo(0);
                    }
                }
            }
        }
    }

    @Test
    void priceCoverageDetectsMissingGapsAndIgnoresClosedDays() {
        // Open Mon (1) 06:00-22:00 and Sat (6) 07:00-24:00; Sun (7) is CLOSED (not in list)
        List<PriceCoverage.OpeningWindow> openingWindows = List.of(
            new PriceCoverage.OpeningWindow(1, TimeOfDay.of(6, 0), TimeOfDay.of(22, 0)),
            new PriceCoverage.OpeningWindow(6, TimeOfDay.of(7, 0), TimeOfDay.END_OF_DAY)
        );

        // FIVE covers Mon 06:00-17:00 (missing 17:00-22:00) and Sat 08:00-22:00 (missing 07:00-08:00 & 22:00-24:00)
        // No rule for Sun (7), which must NOT be reported because Sun is closed
        List<PriceRuleSpec> rules = List.of(
            rule(1, PitchType.FIVE, Set.of(1), "06:00", "17:00", 300_000, "T2 thường"),
            rule(2, PitchType.FIVE, Set.of(6), "08:00", "22:00", 400_000, "T7")
        );

        PriceCoverage.CoverageResult result = PriceCoverage.analyze(Set.of(PitchType.FIVE), openingWindows, rules);

        assertThat(result.complete()).isFalse();
        assertThat(result.gaps()).containsExactly(
            new PriceCoverage.CoverageGap(PitchType.FIVE, 1, TimeOfDay.of(17, 0), TimeOfDay.of(22, 0)),
            new PriceCoverage.CoverageGap(PitchType.FIVE, 6, TimeOfDay.of(7, 0), TimeOfDay.of(8, 0)),
            new PriceCoverage.CoverageGap(PitchType.FIVE, 6, TimeOfDay.of(22, 0), TimeOfDay.END_OF_DAY)
        );

        // When no opening hours are configured -> complete = true with warning note
        PriceCoverage.CoverageResult noHours = PriceCoverage.analyze(Set.of(PitchType.FIVE), List.of(), rules);
        assertThat(noHours.complete()).isTrue();
        assertThat(noHours.gaps()).isEmpty();
        assertThat(noHours.notes()).isNotEmpty();
    }
}
