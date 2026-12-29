package com.example.minifootballbookingsystem.booking.service;

import com.example.minifootballbookingsystem.booking.calculator.BusyInterval;
import com.example.minifootballbookingsystem.booking.calculator.DailyOpening;
import com.example.minifootballbookingsystem.booking.calculator.SlotCalculator;
import com.example.minifootballbookingsystem.booking.calculator.TimeSlot;
import com.example.minifootballbookingsystem.booking.dto.AvailabilityResponse;
import com.example.minifootballbookingsystem.booking.dto.AvailabilityResponse.AvailableSlot;
import com.example.minifootballbookingsystem.booking.dto.AvailabilityResponse.PitchAvailability;
import com.example.minifootballbookingsystem.booking.dto.AvailabilityResponse.VenueSummary;
import com.example.minifootballbookingsystem.booking.entity.Booking;
import com.example.minifootballbookingsystem.booking.repository.BookingRepository;
import com.example.minifootballbookingsystem.common.exception.FieldValidationException;
import com.example.minifootballbookingsystem.common.exception.ResourceNotFoundException;
import com.example.minifootballbookingsystem.common.time.TimeOfDay;
import com.example.minifootballbookingsystem.pitch.entity.Closure;
import com.example.minifootballbookingsystem.pitch.entity.OpeningHour;
import com.example.minifootballbookingsystem.pitch.entity.Pitch;
import com.example.minifootballbookingsystem.pitch.entity.PitchType;
import com.example.minifootballbookingsystem.pitch.repository.ClosureRepository;
import com.example.minifootballbookingsystem.pitch.repository.OpeningHourRepository;
import com.example.minifootballbookingsystem.pitch.repository.PitchRepository;
import com.example.minifootballbookingsystem.pricing.calculator.PriceCalculator;
import com.example.minifootballbookingsystem.pricing.calculator.PriceNotAvailableException;
import com.example.minifootballbookingsystem.pricing.calculator.PriceQuote;
import com.example.minifootballbookingsystem.pricing.calculator.PriceRuleSpec;
import com.example.minifootballbookingsystem.pricing.entity.PriceRule;
import com.example.minifootballbookingsystem.pricing.repository.PriceRuleRepository;
import com.example.minifootballbookingsystem.venue.entity.Venue;
import com.example.minifootballbookingsystem.venue.repository.VenueRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Computes available booking slots and prices for a venue on a given date.
 */
@Service
@Transactional(readOnly = true)
public class AvailabilityService {

    private static final Set<Integer> ALLOWED_DURATIONS = Set.of(60, 90, 120);

    private final VenueRepository venueRepository;
    private final PitchRepository pitchRepository;
    private final OpeningHourRepository openingHourRepository;
    private final PriceRuleRepository priceRuleRepository;
    private final BookingRepository bookingRepository;
    private final ClosureRepository closureRepository;
    private final Clock clock;

    public AvailabilityService(
        VenueRepository venueRepository,
        PitchRepository pitchRepository,
        OpeningHourRepository openingHourRepository,
        PriceRuleRepository priceRuleRepository,
        BookingRepository bookingRepository,
        ClosureRepository closureRepository,
        Clock clock
    ) {
        this.venueRepository = venueRepository;
        this.pitchRepository = pitchRepository;
        this.openingHourRepository = openingHourRepository;
        this.priceRuleRepository = priceRuleRepository;
        this.bookingRepository = bookingRepository;
        this.closureRepository = closureRepository;
        this.clock = clock;
    }

    /**
     * Tính danh sách khung giờ trống kèm giá cho từng sân active của cụm sân trong ngày được chọn.
     *
     * <p>Các khung giờ không tính được giá (thiếu quy tắc trong {@code price_rules}) sẽ bị loại
     * khỏi kết quả vì khách không thể đặt được. Sân active không còn khung giờ trống hoặc ngày nghỉ
     * cả ngày vẫn được liệt kê với danh sách {@code slots} rỗng.
     *
     * @param slug mã định danh cụm sân trên URL
     * @param date ngày cần tra cứu theo múi giờ cụm sân
     * @param durationMin thời lượng đá (phút): 60, 90 hoặc 120 và chia hết cho {@code slotStepMin}
     * @param pitchType loại sân cần lọc (có thể null để lấy tất cả)
     * @return danh sách khung giờ trống kèm giá theo từng sân
     */
    public AvailabilityResponse getAvailability(
        String slug,
        LocalDate date,
        Integer durationMin,
        PitchType pitchType
    ) {
        Venue venue = venueRepository.findBySlug(slug)
            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy cụm sân: " + slug));

        ZoneId zoneId = ZoneId.of(venue.getTimezone());
        Instant now = Instant.now(clock);
        LocalDate today = now.atZone(zoneId).toLocalDate();

        validateParameters(venue, date, today, durationMin);

        VenueSummary summary = new VenueSummary(
            venue.getName(),
            venue.getSlug(),
            venue.getTimezone(),
            venue.getSlotStepMin()
        );

        List<Pitch> pitches = pitchRepository.findByVenueIdAndActiveTrueOrderByIdAsc(venue.getId());
        if (pitchType != null) {
            pitches = pitches.stream()
                .filter(p -> p.getType() == pitchType)
                .toList();
        }

        short weekday = (short) date.getDayOfWeek().getValue();
        Optional<OpeningHour> openingHourOpt = openingHourRepository.findByVenueIdAndWeekday(venue.getId(), weekday);

        if (pitches.isEmpty() || openingHourOpt.isEmpty()) {
            List<PitchAvailability> emptyPitches = pitches.stream()
                .map(p -> new PitchAvailability(p.getId(), p.getName(), p.getType(), List.of()))
                .toList();
            return new AvailabilityResponse(summary, date, durationMin, emptyPitches);
        }

        List<PriceRuleSpec> ruleSpecs = priceRuleRepository.findByVenueId(venue.getId()).stream()
            .map(AvailabilityService::toPriceRuleSpec)
            .toList();

        Instant dayStart = date.atStartOfDay(zoneId).toInstant();
        Instant dayEnd = date.plusDays(1).atStartOfDay(zoneId).toInstant();

        List<Long> pitchIds = pitches.stream().map(Pitch::getId).toList();
        Map<Long, List<BusyInterval>> busyByPitch = loadBusyIntervals(pitchIds, dayStart, dayEnd);

        OpeningHour openingHour = openingHourOpt.get();
        DailyOpening dailyOpening = new DailyOpening(openingHour.getOpenTime(), openingHour.getCloseTime());
        Instant earliestStart = now.plus(Duration.ofMinutes(venue.getMinNoticeMin()));
        Instant latestStartExclusive = today.plusDays(venue.getMaxAdvanceDays() + 1L)
            .atStartOfDay(zoneId)
            .toInstant();

        List<PitchAvailability> result = new ArrayList<>(pitches.size());
        for (Pitch pitch : pitches) {
            List<BusyInterval> busy = busyByPitch.getOrDefault(pitch.getId(), List.of());
            List<TimeSlot> candidateSlots = SlotCalculator.calculate(
                date,
                zoneId,
                dailyOpening,
                busy,
                durationMin,
                venue.getSlotStepMin(),
                earliestStart,
                latestStartExclusive
            );

            List<AvailableSlot> availableSlots = new ArrayList<>(candidateSlots.size());
            for (TimeSlot slot : candidateSlots) {
                try {
                    PriceQuote quote = PriceCalculator.calculate(
                        pitch.getType(),
                        slot.start(),
                        slot.end(),
                        zoneId,
                        ruleSpecs
                    );
                    TimeOfDay startTime = TimeOfDay.fromLocalTime(slot.start().atZone(zoneId).toLocalTime());
                    TimeOfDay endTime = slot.end().equals(dayEnd)
                        ? TimeOfDay.END_OF_DAY
                        : TimeOfDay.fromLocalTime(slot.end().atZone(zoneId).toLocalTime());
                    availableSlots.add(new AvailableSlot(
                        startTime,
                        endTime,
                        slot.start(),
                        slot.end(),
                        quote.total()
                    ));
                } catch (PriceNotAvailableException ignored) {
                    // Khung giờ thiếu quy tắc giá thì loại khỏi kết quả (không đặt được).
                }
            }

            result.add(new PitchAvailability(pitch.getId(), pitch.getName(), pitch.getType(), availableSlots));
        }

        return new AvailabilityResponse(summary, date, durationMin, result);
    }

    private void validateParameters(Venue venue, LocalDate date, LocalDate today, Integer durationMin) {
        Map<String, String> errors = new LinkedHashMap<>();

        if (date == null) {
            errors.put("date", "Ngày tra cứu không được để trống");
        } else if (date.isBefore(today)) {
            errors.put("date", "Ngày tra cứu không được ở quá khứ");
        } else if (date.isAfter(today.plusDays(venue.getMaxAdvanceDays()))) {
            errors.put("date", "Chỉ được xem lịch trước tối đa " + venue.getMaxAdvanceDays() + " ngày");
        }

        if (durationMin == null) {
            errors.put("durationMin", "Thời lượng không được để trống");
        } else if (!ALLOWED_DURATIONS.contains(durationMin)) {
            errors.put("durationMin", "Thời lượng chỉ chấp nhận 60, 90 hoặc 120 phút");
        } else if (durationMin % venue.getSlotStepMin() != 0) {
            errors.put(
                "durationMin",
                "Thời lượng phải là bội số của bước khung giờ (" + venue.getSlotStepMin() + " phút)"
            );
        }

        if (!errors.isEmpty()) {
            throw new FieldValidationException("Tham số tra cứu giờ trống không hợp lệ", errors);
        }
    }

    private Map<Long, List<BusyInterval>> loadBusyIntervals(
        List<Long> pitchIds,
        Instant dayStart,
        Instant dayEnd
    ) {
        Map<Long, List<BusyInterval>> busyByPitch = new HashMap<>();

        List<Booking> bookings = bookingRepository.findNonCancelledOverlappingByPitchIds(pitchIds, dayStart, dayEnd);
        for (Booking booking : bookings) {
            busyByPitch.computeIfAbsent(booking.getPitch().getId(), ignored -> new ArrayList<>())
                .add(new BusyInterval(booking.getStartAt(), booking.getEndAt()));
        }

        List<Closure> closures = closureRepository.findOverlappingByPitchIds(pitchIds, dayStart, dayEnd);
        for (Closure closure : closures) {
            busyByPitch.computeIfAbsent(closure.getPitch().getId(), ignored -> new ArrayList<>())
                .add(new BusyInterval(closure.getStartAt(), closure.getEndAt()));
        }

        return busyByPitch;
    }

    private static PriceRuleSpec toPriceRuleSpec(PriceRule rule) {
        Set<Integer> weekdays = rule.getWeekdays().stream()
            .map(Short::intValue)
            .collect(Collectors.toSet());
        return new PriceRuleSpec(
            rule.getId(),
            rule.getPitchType(),
            weekdays,
            rule.getStartTime(),
            rule.getEndTime(),
            rule.getPricePerHour(),
            rule.getLabel()
        );
    }
}
