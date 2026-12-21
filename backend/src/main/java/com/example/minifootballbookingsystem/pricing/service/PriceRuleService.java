package com.example.minifootballbookingsystem.pricing.service;

import com.example.minifootballbookingsystem.common.exception.ConflictException;
import com.example.minifootballbookingsystem.common.exception.FieldValidationException;
import com.example.minifootballbookingsystem.common.exception.ResourceNotFoundException;
import com.example.minifootballbookingsystem.common.time.TimeOfDay;
import com.example.minifootballbookingsystem.pitch.entity.OpeningHour;
import com.example.minifootballbookingsystem.pitch.entity.Pitch;
import com.example.minifootballbookingsystem.pitch.entity.PitchType;
import com.example.minifootballbookingsystem.pitch.repository.OpeningHourRepository;
import com.example.minifootballbookingsystem.pitch.repository.PitchRepository;
import com.example.minifootballbookingsystem.pricing.calculator.PriceCalculator;
import com.example.minifootballbookingsystem.pricing.calculator.PriceCoverage;
import com.example.minifootballbookingsystem.pricing.calculator.PriceNotAvailableException;
import com.example.minifootballbookingsystem.pricing.calculator.PriceQuote;
import com.example.minifootballbookingsystem.pricing.calculator.PriceRuleSpec;
import com.example.minifootballbookingsystem.pricing.dto.PriceCoverageResponse;
import com.example.minifootballbookingsystem.pricing.dto.PriceQuoteResponse;
import com.example.minifootballbookingsystem.pricing.dto.PriceRuleResponse;
import com.example.minifootballbookingsystem.pricing.dto.SavePriceRuleRequest;
import com.example.minifootballbookingsystem.pricing.entity.PriceRule;
import com.example.minifootballbookingsystem.pricing.exception.PriceRuleOverlapException;
import com.example.minifootballbookingsystem.pricing.repository.PriceRuleRepository;
import com.example.minifootballbookingsystem.venue.entity.Venue;
import com.example.minifootballbookingsystem.venue.repository.VenueRepository;
import com.example.minifootballbookingsystem.venue.service.VenueAccessService;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Owner pricing rule management, opening-hours coverage check, and price quote preview.
 */
@Service
@Transactional(readOnly = true)
public class PriceRuleService {

    public static final int MAX_PRICE_RULES_PER_VENUE = 100;
    public static final int MAX_PRICE_PER_HOUR = 10_000_000;
    public static final int PRICE_MULTIPLE = 1_000;
    public static final int MAX_LABEL_LENGTH = 40;
    public static final int MIN_QUOTE_DURATION_MIN = 15;
    public static final int MAX_QUOTE_DURATION_MIN = 480;
    public static final int QUOTE_DURATION_STEP_MIN = 15;

    private final VenueAccessService venueAccessService;
    private final VenueRepository venueRepository;
    private final PitchRepository pitchRepository;
    private final OpeningHourRepository openingHourRepository;
    private final PriceRuleRepository priceRuleRepository;

    public PriceRuleService(
        VenueAccessService venueAccessService,
        VenueRepository venueRepository,
        PitchRepository pitchRepository,
        OpeningHourRepository openingHourRepository,
        PriceRuleRepository priceRuleRepository
    ) {
        this.venueAccessService = venueAccessService;
        this.venueRepository = venueRepository;
        this.pitchRepository = pitchRepository;
        this.openingHourRepository = openingHourRepository;
        this.priceRuleRepository = priceRuleRepository;
    }

    public List<PriceRuleResponse> listRules(Long venueId, Long ownerId) {
        venueAccessService.requireOwnedVenue(venueId, ownerId);

        return priceRuleRepository.findByVenueId(venueId).stream()
            .map(PriceRuleService::toResponse)
            .sorted(Comparator
                .comparingInt((PriceRuleResponse r) -> r.pitchType().ordinal())
                .thenComparingInt(r -> r.weekdays().isEmpty() ? 99 : r.weekdays().getFirst())
                .thenComparing(PriceRuleResponse::startTime)
                .thenComparing(PriceRuleResponse::id))
            .toList();
    }

    @Transactional
    public PriceRuleResponse createRule(Long venueId, Long ownerId, SavePriceRuleRequest request) {
        Venue venue = venueAccessService.requireOwnedVenue(venueId, ownerId);
        ValidatedRule validated = validateRule(request, venue.getSlotStepMin());

        Venue lockedVenue = venueRepository.findByIdForUpdate(venueId)
            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy cụm sân ID=" + venueId));

        if (priceRuleRepository.countByVenueId(venueId) >= MAX_PRICE_RULES_PER_VENUE) {
            throw new ConflictException(
                "Mỗi cụm sân chỉ được tạo tối đa " + MAX_PRICE_RULES_PER_VENUE + " quy tắc giá"
            );
        }

        ensureNoOverlap(venueId, null, validated);

        PriceRule entity = new PriceRule();
        entity.setVenue(lockedVenue);
        entity.setPitchType(validated.pitchType());
        entity.setWeekdays(validated.sortedWeekdays().stream().map(Integer::shortValue).toList());
        entity.setStartTime(validated.startTime());
        entity.setEndTime(validated.endTime());
        entity.setPricePerHour(validated.pricePerHour());
        entity.setLabel(validated.label());

        PriceRule saved = priceRuleRepository.saveAndFlush(entity);
        return toResponse(saved);
    }

    @Transactional
    public PriceRuleResponse updateRule(Long venueId, Long ownerId, Long ruleId, SavePriceRuleRequest request) {
        Venue venue = venueAccessService.requireOwnedVenue(venueId, ownerId);
        ValidatedRule validated = validateRule(request, venue.getSlotStepMin());

        venueRepository.findByIdForUpdate(venueId)
            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy cụm sân ID=" + venueId));

        PriceRule entity = priceRuleRepository.findByIdAndVenueId(ruleId, venueId)
            .orElseThrow(() -> new ResourceNotFoundException(
                "Không tìm thấy quy tắc giá ID=" + ruleId + " trong cụm sân này"
            ));

        ensureNoOverlap(venueId, ruleId, validated);

        entity.setPitchType(validated.pitchType());
        entity.setWeekdays(validated.sortedWeekdays().stream().map(Integer::shortValue).toList());
        entity.setStartTime(validated.startTime());
        entity.setEndTime(validated.endTime());
        entity.setPricePerHour(validated.pricePerHour());
        entity.setLabel(validated.label());

        PriceRule saved = priceRuleRepository.saveAndFlush(entity);
        return toResponse(saved);
    }

    @Transactional
    public void deleteRule(Long venueId, Long ownerId, Long ruleId) {
        venueAccessService.requireOwnedVenue(venueId, ownerId);
        venueRepository.findByIdForUpdate(venueId)
            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy cụm sân ID=" + venueId));

        PriceRule entity = priceRuleRepository.findByIdAndVenueId(ruleId, venueId)
            .orElseThrow(() -> new ResourceNotFoundException(
                "Không tìm thấy quy tắc giá ID=" + ruleId + " trong cụm sân này"
            ));

        priceRuleRepository.delete(entity);
    }

    public PriceCoverageResponse getCoverage(Long venueId, Long ownerId) {
        venueAccessService.requireOwnedVenue(venueId, ownerId);

        Set<PitchType> activePitchTypes = pitchRepository.findByVenueIdAndActiveTrueOrderByIdAsc(venueId)
            .stream()
            .map(Pitch::getType)
            .collect(Collectors.toSet());

        List<PriceCoverage.OpeningWindow> openingWindows = openingHourRepository
            .findByVenueIdOrderByWeekdayAsc(venueId)
            .stream()
            .map(oh -> new PriceCoverage.OpeningWindow(
                oh.getWeekday().intValue(),
                oh.getOpenTime(),
                oh.getCloseTime()
            ))
            .toList();

        List<PriceRuleSpec> ruleSpecs = priceRuleRepository.findByVenueId(venueId)
            .stream()
            .map(PriceRuleService::toSpec)
            .toList();

        PriceCoverage.CoverageResult result = PriceCoverage.analyze(activePitchTypes, openingWindows, ruleSpecs);
        return new PriceCoverageResponse(result.complete(), result.gaps(), result.notes());
    }

    public PriceQuoteResponse getPriceQuote(
        Long venueId,
        Long ownerId,
        PitchType pitchType,
        LocalDate date,
        String startTimeRaw,
        Integer durationMin
    ) {
        Venue venue = venueAccessService.requireOwnedVenue(venueId, ownerId);

        Map<String, String> errors = new LinkedHashMap<>();
        if (pitchType == null) {
            errors.put("pitchType", "Loại sân không được để trống");
        }
        if (date == null) {
            errors.put("date", "Ngày xem trước không được để trống");
        }

        int slotStepMin = venue.getSlotStepMin();
        TimeOfDay startTime = null;
        if (startTimeRaw == null || startTimeRaw.isBlank()) {
            errors.put("startTime", "Giờ bắt đầu không được để trống");
        } else {
            Optional<TimeOfDay> parsed = TimeOfDay.tryParse(startTimeRaw);
            if (parsed.isEmpty() || parsed.get().isEndOfDay()) {
                errors.put("startTime", "Giờ bắt đầu không hợp lệ (định dạng HH:mm, từ 00:00 đến 23:59)");
            } else if (!parsed.get().isMultipleOf(slotStepMin)) {
                errors.put(
                    "startTime",
                    "Giờ bắt đầu phải là bội số của bước khung giờ (" + slotStepMin + " phút)"
                );
            } else {
                startTime = parsed.get();
            }
        }

        if (durationMin == null) {
            errors.put("durationMin", "Thời lượng không được để trống");
        } else if (durationMin < MIN_QUOTE_DURATION_MIN
            || durationMin > MAX_QUOTE_DURATION_MIN
            || durationMin % QUOTE_DURATION_STEP_MIN != 0) {
            errors.put("durationMin", "Thời lượng phải từ 15 đến 480 phút và là bội số của 15 phút");
        }

        if (!errors.isEmpty()) {
            throw new FieldValidationException(errors);
        }

        ZoneId zoneId = ZoneId.of(venue.getTimezone());
        Instant startAt = date.atTime(startTime.hour(), startTime.minute()).atZone(zoneId).toInstant();
        Instant endAt = startAt.plus(Duration.ofMinutes(durationMin));

        List<PriceRuleSpec> ruleSpecs = priceRuleRepository.findByVenueIdAndPitchType(venueId, pitchType)
            .stream()
            .map(PriceRuleService::toSpec)
            .toList();

        try {
            PriceQuote quote = PriceCalculator.calculate(pitchType, startAt, endAt, zoneId, ruleSpecs);
            return PriceQuoteResponse.available(quote.total(), quote.segments());
        } catch (PriceNotAvailableException ex) {
            return PriceQuoteResponse.unavailable(ex.getMissing());
        }
    }

    private void ensureNoOverlap(Long venueId, Long excludeRuleId, ValidatedRule candidate) {
        List<PriceRule> existingRules = priceRuleRepository.findByVenueIdAndPitchType(venueId, candidate.pitchType());
        Set<Integer> candidateDays = new HashSet<>(candidate.sortedWeekdays());

        for (PriceRule existing : existingRules) {
            if (excludeRuleId != null && excludeRuleId.equals(existing.getId())) {
                continue;
            }
            if (!candidate.startTime().isBefore(existing.getEndTime())
                || !existing.getStartTime().isBefore(candidate.endTime())) {
                continue;
            }

            List<Integer> commonWeekdays = existing.getWeekdays().stream()
                .map(Short::intValue)
                .filter(candidateDays::contains)
                .sorted()
                .distinct()
                .toList();

            if (!commonWeekdays.isEmpty()) {
                String daysText = commonWeekdays.stream()
                    .map(PriceRuleService::shortWeekdayLabel)
                    .collect(Collectors.joining(", "));
                String detail = "Quy tắc giá bị chồng khung giờ với quy tắc #" + existing.getId()
                    + " (" + daysText + ", " + existing.getStartTime() + "–" + existing.getEndTime() + ")";
                throw new PriceRuleOverlapException(
                    detail,
                    new PriceRuleOverlapException.ConflictDetail(
                        existing.getId(),
                        existing.getPitchType(),
                        commonWeekdays,
                        existing.getStartTime(),
                        existing.getEndTime(),
                        existing.getLabel()
                    )
                );
            }
        }
    }

    private static ValidatedRule validateRule(SavePriceRuleRequest request, int slotStepMin) {
        Map<String, String> errors = new LinkedHashMap<>();

        if (request.pitchType() == null) {
            errors.put("pitchType", "Loại sân không được để trống");
        }

        List<Integer> sortedWeekdays = List.of();
        if (request.weekdays() == null || request.weekdays().isEmpty()) {
            errors.put("weekdays", "Phải chọn ít nhất một thứ trong tuần");
        } else {
            Set<Integer> seen = new TreeSet<>();
            boolean invalid = false;
            boolean duplicate = false;
            for (Integer day : request.weekdays()) {
                if (day == null || day < 1 || day > 7) {
                    invalid = true;
                } else if (!seen.add(day)) {
                    duplicate = true;
                }
            }
            if (invalid) {
                errors.put("weekdays", "Thứ trong tuần phải là số nguyên từ 1 (Thứ Hai) đến 7 (Chủ nhật)");
            } else if (duplicate) {
                errors.put("weekdays", "Danh sách thứ trong tuần không được trùng lặp");
            } else {
                sortedWeekdays = new ArrayList<>(seen);
            }
        }

        TimeOfDay start = null;
        if (request.startTime() == null || request.startTime().isBlank()) {
            errors.put("startTime", "Giờ bắt đầu không được để trống");
        } else {
            Optional<TimeOfDay> parsed = TimeOfDay.tryParse(request.startTime());
            if (parsed.isEmpty() || parsed.get().isEndOfDay()) {
                errors.put("startTime", "Giờ bắt đầu không hợp lệ (định dạng HH:mm, từ 00:00 đến 23:59)");
            } else if (!parsed.get().isMultipleOf(slotStepMin)) {
                errors.put("startTime", "Giờ bắt đầu phải là bội số của bước khung giờ (" + slotStepMin + " phút)");
            } else {
                start = parsed.get();
            }
        }

        TimeOfDay end = null;
        if (request.endTime() == null || request.endTime().isBlank()) {
            errors.put("endTime", "Giờ kết thúc không được để trống");
        } else {
            Optional<TimeOfDay> parsed = TimeOfDay.tryParse(request.endTime());
            if (parsed.isEmpty()) {
                errors.put("endTime", "Giờ kết thúc không hợp lệ (định dạng HH:mm, tối đa 24:00)");
            } else if (!parsed.get().isMultipleOf(slotStepMin)) {
                errors.put("endTime", "Giờ kết thúc phải là bội số của bước khung giờ (" + slotStepMin + " phút)");
            } else {
                end = parsed.get();
            }
        }

        if (start != null && end != null && !start.isBefore(end)) {
            errors.put("endTime", "Giờ kết thúc phải sau giờ bắt đầu");
        }

        if (request.pricePerHour() == null) {
            errors.put("pricePerHour", "Giá theo giờ không được để trống");
        } else if (request.pricePerHour() < 0 || request.pricePerHour() > MAX_PRICE_PER_HOUR) {
            errors.put("pricePerHour", "Giá theo giờ phải từ 0 đến 10.000.000đ");
        } else if (request.pricePerHour() % PRICE_MULTIPLE != 0) {
            errors.put("pricePerHour", "Giá theo giờ phải là bội số của 1.000đ");
        }

        if (request.label() != null && request.label().length() > MAX_LABEL_LENGTH) {
            errors.put("label", "Nhãn tối đa 40 ký tự");
        }

        if (!errors.isEmpty()) {
            throw new FieldValidationException(errors);
        }

        return new ValidatedRule(
            request.pitchType(),
            sortedWeekdays,
            start,
            end,
            request.pricePerHour(),
            request.label()
        );
    }

    private record ValidatedRule(
        PitchType pitchType,
        List<Integer> sortedWeekdays,
        TimeOfDay startTime,
        TimeOfDay endTime,
        int pricePerHour,
        String label
    ) {
    }

    private static PriceRuleSpec toSpec(PriceRule rule) {
        Set<Integer> weekdays = rule.getWeekdays().stream()
            .map(Short::intValue)
            .collect(Collectors.toCollection(TreeSet::new));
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

    private static PriceRuleResponse toResponse(PriceRule rule) {
        List<Integer> sortedDays = rule.getWeekdays().stream()
            .map(Short::intValue)
            .sorted()
            .distinct()
            .toList();
        return new PriceRuleResponse(
            rule.getId(),
            rule.getPitchType(),
            sortedDays,
            rule.getStartTime(),
            rule.getEndTime(),
            rule.getPricePerHour(),
            rule.getLabel()
        );
    }

    private static String shortWeekdayLabel(int weekday) {
        return weekday == 7 ? "CN" : "T" + (weekday + 1);
    }
}
