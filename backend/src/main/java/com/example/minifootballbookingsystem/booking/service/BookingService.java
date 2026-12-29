package com.example.minifootballbookingsystem.booking.service;

import com.example.minifootballbookingsystem.booking.dto.CreatePublicBookingRequest;
import com.example.minifootballbookingsystem.booking.dto.CreatePublicBookingResponse;
import com.example.minifootballbookingsystem.booking.dto.CreatePublicBookingResponse.PitchInfo;
import com.example.minifootballbookingsystem.booking.dto.CreatePublicBookingResponse.VenueInfo;
import com.example.minifootballbookingsystem.booking.dto.OwnerBookingResponse;
import com.example.minifootballbookingsystem.booking.entity.Booking;
import com.example.minifootballbookingsystem.booking.entity.BookingSource;
import com.example.minifootballbookingsystem.booking.entity.BookingStatus;
import com.example.minifootballbookingsystem.booking.repository.BookingRepository;
import com.example.minifootballbookingsystem.common.exception.ConflictException;
import com.example.minifootballbookingsystem.common.exception.FieldValidationException;
import com.example.minifootballbookingsystem.common.exception.RateLimitExceededException;
import com.example.minifootballbookingsystem.common.exception.ResourceNotFoundException;
import com.example.minifootballbookingsystem.common.time.TimeOfDay;
import com.example.minifootballbookingsystem.common.util.PhoneNumbers;
import com.example.minifootballbookingsystem.pitch.entity.OpeningHour;
import com.example.minifootballbookingsystem.pitch.entity.Pitch;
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
import com.example.minifootballbookingsystem.venue.service.VenueAccessService;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Handles owner booking queries and public booking creation.
 */
@Service
public class BookingService {

    public static final String OVERLAP_BOOKING_MESSAGE = "Khung giờ vừa có người đặt, vui lòng chọn giờ khác";
    public static final String OVERLAP_CLOSURE_MESSAGE = "Sân đang đóng hoặc bảo trì vào khung giờ này";
    public static final String PRICE_NOT_AVAILABLE_MESSAGE = "Khung giờ này chưa có giá, vui lòng liên hệ sân";

    private static final Set<Integer> ALLOWED_DURATIONS = Set.of(60, 90, 120);
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final int CANCEL_TOKEN_BYTES = 32;

    private final VenueAccessService venueAccessService;
    private final VenueRepository venueRepository;
    private final PitchRepository pitchRepository;
    private final OpeningHourRepository openingHourRepository;
    private final ClosureRepository closureRepository;
    private final PriceRuleRepository priceRuleRepository;
    private final BookingRepository bookingRepository;
    private final Clock clock;

    public BookingService(
        VenueAccessService venueAccessService,
        VenueRepository venueRepository,
        PitchRepository pitchRepository,
        OpeningHourRepository openingHourRepository,
        ClosureRepository closureRepository,
        PriceRuleRepository priceRuleRepository,
        BookingRepository bookingRepository,
        Clock clock
    ) {
        this.venueAccessService = venueAccessService;
        this.venueRepository = venueRepository;
        this.pitchRepository = pitchRepository;
        this.openingHourRepository = openingHourRepository;
        this.closureRepository = closureRepository;
        this.priceRuleRepository = priceRuleRepository;
        this.bookingRepository = bookingRepository;
        this.clock = clock;
    }

    /**
     * Returns all bookings overlapping the given local calendar date for an owned venue.
     */
    @Transactional(readOnly = true)
    public List<OwnerBookingResponse> getOwnerBookingsForDate(Long venueId, Long ownerId, LocalDate date) {
        Venue venue = venueAccessService.requireOwnedVenue(venueId, ownerId);
        ZoneId zoneId = ZoneId.of(venue.getTimezone());
        Instant dayStart = date.atStartOfDay(zoneId).toInstant();
        Instant dayEnd = date.plusDays(1).atStartOfDay(zoneId).toInstant();

        return bookingRepository.findOverlappingInDay(venue.getId(), dayStart, dayEnd)
            .stream()
            .map(BookingService::toOwnerBookingResponse)
            .toList();
    }

    /**
     * Tạo lượt đặt sân công khai cho khách vãng lai trong một transaction (THIET_KE.md mục 5).
     *
     * <p>Không ghi log {@code cancelToken}, tên khách hoặc số điện thoại.
     *
     * @param slug mã định danh cụm sân trên URL
     * @param request thông tin đặt sân của khách
     * @return tóm tắt lượt đặt kèm {@code cancelToken} (không chứa id booking, SĐT hay ownerId)
     */
    @Transactional
    public CreatePublicBookingResponse createPublicBooking(String slug, CreatePublicBookingRequest request) {
        // 1. Tìm cụm sân & sân thuộc cụm đang active (không lộ sự khác biệt giữa không tồn tại / cụm khác / đã tắt)
        Venue venue = venueRepository.findBySlug(slug)
            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy cụm sân"));

        // Khóa bi quan theo từng sân (SELECT ... FOR UPDATE) để tránh deadlock GiST (40P01) khi nhiều
        // request đồng thời đặt trùng một sân; các sân khác nhau vẫn chạy song song.
        // Exclusion constraint no_overlapping_bookings ở DB vẫn là lưới an toàn cuối cùng.
        Pitch pitch = pitchRepository.findByIdAndVenueIdForUpdate(request.pitchId(), venue.getId())
            .filter(p -> Boolean.TRUE.equals(p.getActive()))
            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy sân phù hợp"));

        // 2. Validate cấu trúc theo múi giờ cụm sân và bean Clock
        ZoneId zoneId = ZoneId.of(venue.getTimezone());
        Instant now = Instant.now(clock);
        LocalDate today = now.atZone(zoneId).toLocalDate();
        int stepMin = venue.getSlotStepMin();
        int durationMin = request.durationMin();
        Instant startAt = request.startAt();
        ZonedDateTime startZdt = startAt.atZone(zoneId);
        LocalDate bookingDate = startZdt.toLocalDate();

        validateBookingWindow(venue, startAt, startZdt, bookingDate, today, now, durationMin, stepMin, zoneId);

        Instant endAt = startZdt.plusMinutes(durationMin).toInstant();
        Instant dayEnd = bookingDate.plusDays(1).atStartOfDay(zoneId).toInstant();

        // 3. Kiểm tra chồng lấn closure và booking chưa hủy (nửa mở: chạm sát hợp lệ)
        if (closureRepository.existsOverlappingByPitchId(pitch.getId(), startAt, endAt)) {
            throw new ConflictException(OVERLAP_CLOSURE_MESSAGE);
        }
        if (bookingRepository.existsNonCancelledOverlappingByPitchId(pitch.getId(), startAt, endAt)) {
            throw new ConflictException(OVERLAP_BOOKING_MESSAGE);
        }

        // 4. Tính giá qua PriceCalculator (không tin giá từ client)
        List<PriceRuleSpec> ruleSpecs = priceRuleRepository.findByVenueIdAndPitchType(venue.getId(), pitch.getType())
            .stream()
            .map(BookingService::toPriceRuleSpec)
            .toList();

        PriceQuote quote;
        try {
            quote = PriceCalculator.calculate(pitch.getType(), startAt, endAt, zoneId, ruleSpecs);
        } catch (PriceNotAvailableException ex) {
            throw new ConflictException(PRICE_NOT_AVAILABLE_MESSAGE);
        }

        // 5. Giới hạn lượt đặt đang chờ theo SĐT đã chuẩn hóa (best-effort khi có request song song cùng SĐT)
        String normalizedPhone = PhoneNumbers.normalize(request.phone());
        long pendingCount = bookingRepository.countByVenueIdAndPhoneAndStatusAndStartAtAfter(
            venue.getId(),
            normalizedPhone,
            BookingStatus.CONFIRMED,
            now
        );
        if (pendingCount >= venue.getMaxPendingPerPhone()) {
            throw new RateLimitExceededException(
                "Số điện thoại này đã đạt giới hạn tối đa "
                    + venue.getMaxPendingPerPhone()
                    + " lượt đặt đang chờ tại cụm sân này"
            );
        }

        // 6. Tạo booking và flush; vi phạm no_overlapping_bookings khi đua nhau được GlobalExceptionHandler trả 409
        String cancelToken = generateCancelToken();
        Booking booking = new Booking();
        booking.setVenue(venue);
        booking.setPitch(pitch);
        booking.setCustomerName(request.customerName());
        booking.setPhone(normalizedPhone);
        booking.setTeamName(request.teamName());
        booking.setStartAt(startAt);
        booking.setEndAt(endAt);
        booking.setPrice(quote.total());
        booking.setStatus(BookingStatus.CONFIRMED);
        booking.setSource(BookingSource.ONLINE);
        booking.setCancelToken(cancelToken);
        booking.setSeenByOwner(Boolean.FALSE);
        booking.setCreatedAt(now);

        bookingRepository.saveAndFlush(booking);

        TimeOfDay startTime = TimeOfDay.fromLocalTime(startZdt.toLocalTime());
        TimeOfDay endTime = endAt.equals(dayEnd)
            ? TimeOfDay.END_OF_DAY
            : TimeOfDay.fromLocalTime(endAt.atZone(zoneId).toLocalTime());
        Instant cancelDeadline = startAt.minus(Duration.ofHours(venue.getCancelBeforeHours()));

        return new CreatePublicBookingResponse(
            cancelToken,
            BookingStatus.CONFIRMED,
            new VenueInfo(venue.getName(), venue.getSlug()),
            new PitchInfo(pitch.getName(), pitch.getType()),
            startTime,
            endTime,
            startAt,
            endAt,
            durationMin,
            quote.total(),
            booking.getCustomerName(),
            booking.getTeamName(),
            cancelDeadline
        );
    }

    private void validateBookingWindow(
        Venue venue,
        Instant startAt,
        ZonedDateTime startZdt,
        LocalDate bookingDate,
        LocalDate today,
        Instant now,
        int durationMin,
        int stepMin,
        ZoneId zoneId
    ) {
        Map<String, String> errors = new LinkedHashMap<>();

        if (!ALLOWED_DURATIONS.contains(durationMin)) {
            errors.put("durationMin", "Thời lượng chỉ chấp nhận 60, 90 hoặc 120 phút");
        } else if (durationMin % stepMin != 0) {
            errors.put("durationMin", "Thời lượng phải là bội số của bước khung giờ (" + stepMin + " phút)");
        }

        Instant earliestStart = now.plus(Duration.ofMinutes(venue.getMinNoticeMin()));
        LocalDate maxDate = today.plusDays(venue.getMaxAdvanceDays());

        if (startAt.isBefore(now)) {
            errors.put("startAt", "Không thể đặt khung giờ trong quá khứ");
        } else if (startAt.isBefore(earliestStart)) {
            errors.put("startAt", "Cần đặt trước tối thiểu " + venue.getMinNoticeMin() + " phút");
        } else if (bookingDate.isAfter(maxDate)) {
            errors.put("startAt", "Chỉ được đặt trước tối đa " + venue.getMaxAdvanceDays() + " ngày");
        } else {
            short weekday = (short) bookingDate.getDayOfWeek().getValue();
            Optional<OpeningHour> openingHourOpt = openingHourRepository.findByVenueIdAndWeekday(venue.getId(), weekday);
            if (openingHourOpt.isEmpty()) {
                errors.put("startAt", "Sân nghỉ vào ngày này, vui lòng chọn ngày khác");
            } else {
                OpeningHour oh = openingHourOpt.get();
                ZonedDateTime openZdt = bookingDate
                    .atTime(oh.getOpenTime().hour(), oh.getOpenTime().minute())
                    .atZone(zoneId);
                ZonedDateTime closeZdt = oh.getCloseTime().isEndOfDay()
                    ? bookingDate.plusDays(1).atStartOfDay(zoneId)
                    : bookingDate.atTime(oh.getCloseTime().hour(), oh.getCloseTime().minute()).atZone(zoneId);

                Instant candidateEnd = startZdt.plusMinutes(durationMin).toInstant();
                if (startAt.isBefore(openZdt.toInstant())
                    || (!errors.containsKey("durationMin") && candidateEnd.isAfter(closeZdt.toInstant()))) {
                    errors.put(
                        "startAt",
                        "Khung giờ nằm ngoài giờ mở cửa (" + oh.getOpenTime() + "–" + oh.getCloseTime() + ")"
                    );
                } else if (startZdt.getSecond() != 0
                    || startZdt.getNano() != 0
                    || oh.getOpenTime().minutesUntil(TimeOfDay.fromLocalTime(startZdt.toLocalTime())) % stepMin != 0) {
                    errors.put(
                        "startAt",
                        "Giờ bắt đầu phải cách giờ mở cửa (" + oh.getOpenTime() + ") một bội số của " + stepMin + " phút"
                    );
                }
            }
        }

        if (!errors.isEmpty()) {
            throw new FieldValidationException("Thông tin đặt sân không hợp lệ", errors);
        }
    }

    private static String generateCancelToken() {
        byte[] bytes = new byte[CANCEL_TOKEN_BYTES];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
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

    private static OwnerBookingResponse toOwnerBookingResponse(Booking booking) {
        return new OwnerBookingResponse(
            booking.getId(),
            booking.getVenue().getId(),
            booking.getPitch().getId(),
            booking.getPitch().getName(),
            booking.getPitch().getType(),
            booking.getCustomerName(),
            booking.getPhone(),
            booking.getTeamName(),
            booking.getStartAt(),
            booking.getEndAt(),
            booking.getPrice(),
            booking.getStatus(),
            booking.getSource(),
            booking.getSeenByOwner(),
            booking.getCreatedAt()
        );
    }
}
