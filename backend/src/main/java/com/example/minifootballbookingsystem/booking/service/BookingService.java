package com.example.minifootballbookingsystem.booking.service;

import com.example.minifootballbookingsystem.booking.config.BookingProperties;
import com.example.minifootballbookingsystem.booking.dto.CancelBlockedReason;
import com.example.minifootballbookingsystem.booking.dto.CreateManualBookingRequest;
import com.example.minifootballbookingsystem.booking.dto.CreateManualBookingResponse;
import com.example.minifootballbookingsystem.booking.dto.CreatePublicBookingRequest;
import com.example.minifootballbookingsystem.booking.dto.CreatePublicBookingResponse;
import com.example.minifootballbookingsystem.booking.dto.CreatePublicBookingResponse.PitchInfo;
import com.example.minifootballbookingsystem.booking.dto.CreatePublicBookingResponse.VenueInfo;
import com.example.minifootballbookingsystem.booking.dto.OwnerBookingResponse;
import com.example.minifootballbookingsystem.booking.dto.PublicBookingDetailResponse;
import com.example.minifootballbookingsystem.booking.dto.UnseenBookingCountResponse;
import com.example.minifootballbookingsystem.booking.entity.Booking;
import com.example.minifootballbookingsystem.booking.entity.BookingSource;
import com.example.minifootballbookingsystem.booking.entity.BookingStatus;
import com.example.minifootballbookingsystem.booking.exception.CancelDeadlinePassedException;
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
import jakarta.persistence.EntityManager;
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
import java.util.regex.Pattern;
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
    public static final String OWNER_PRICE_NOT_AVAILABLE_MESSAGE = "Khung giờ này chưa có giá, hãy thêm quy tắc giá trước";
    public static final String BOOKING_NOT_FOUND_MESSAGE = "Không tìm thấy lượt đặt sân";
    public static final String BOOKING_NOT_CANCELLABLE_MESSAGE = "Lượt đặt này không thể hủy";
    public static final String CANCEL_DEADLINE_PASSED_MESSAGE = "Đã quá hạn hủy. Vui lòng liên hệ sân";
    public static final String BEFORE_START_TIME_MESSAGE = "Chưa đến giờ đá";
    public static final String ALREADY_CANCELLED_TRANSITION_MESSAGE = "Lượt đặt đã hủy, hãy tạo lịch mới";
    public static final String INVALID_STATUS_TRANSITION_MESSAGE = "Không thể chuyển sang trạng thái này";

    private static final Set<Integer> ALLOWED_DURATIONS = Set.of(60, 90, 120);
    private static final int MAX_MANUAL_DURATION_MIN = 240;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final int CANCEL_TOKEN_BYTES = 32;
    /** Cho phép cả token 43 ký tự từ SecureRandom lẫn token seed demo-token-* trong V2. */
    private static final Pattern CANCEL_TOKEN_PATTERN = Pattern.compile("^[A-Za-z0-9_-]{16,64}$");

    private final VenueAccessService venueAccessService;
    private final VenueRepository venueRepository;
    private final PitchRepository pitchRepository;
    private final OpeningHourRepository openingHourRepository;
    private final ClosureRepository closureRepository;
    private final PriceRuleRepository priceRuleRepository;
    private final BookingRepository bookingRepository;
    private final BookingProperties bookingProperties;
    private final EntityManager entityManager;
    private final Clock clock;

    public BookingService(
        VenueAccessService venueAccessService,
        VenueRepository venueRepository,
        PitchRepository pitchRepository,
        OpeningHourRepository openingHourRepository,
        ClosureRepository closureRepository,
        PriceRuleRepository priceRuleRepository,
        BookingRepository bookingRepository,
        BookingProperties bookingProperties,
        EntityManager entityManager,
        Clock clock
    ) {
        this.venueAccessService = venueAccessService;
        this.venueRepository = venueRepository;
        this.pitchRepository = pitchRepository;
        this.openingHourRepository = openingHourRepository;
        this.closureRepository = closureRepository;
        this.priceRuleRepository = priceRuleRepository;
        this.bookingRepository = bookingRepository;
        this.bookingProperties = bookingProperties;
        this.entityManager = entityManager;
        this.clock = clock;
    }

    /**
     * Returns all bookings starting on the given local calendar date for an owned venue.
     * Overnight bookings appear strictly on their start date in the venue's timezone.
     */
    @Transactional(readOnly = true)
    public List<OwnerBookingResponse> getOwnerBookingsForDate(Long venueId, Long ownerId, LocalDate date) {
        Venue venue = venueAccessService.requireOwnedVenue(venueId, ownerId);
        ZoneId zoneId = ZoneId.of(venue.getTimezone());
        Instant dayStart = date.atStartOfDay(zoneId).toInstant();
        Instant dayEnd = date.plusDays(1).atStartOfDay(zoneId).toInstant();

        return bookingRepository.findStartingInDay(venue.getId(), dayStart, dayEnd)
            .stream()
            .map(booking -> toOwnerBookingResponse(booking, zoneId))
            .toList();
    }

    /**
     * Updates a booking's status with a pessimistic row lock ({@code SELECT ... FOR UPDATE})
     * on the booking row to prevent races with customer self-cancellation.
     */
    @Transactional
    public OwnerBookingResponse updateBookingStatus(Long bookingId, Long ownerId, BookingStatus targetStatus) {
        applyTransactionLockTimeout();
        Booking booking = bookingRepository.findByIdForUpdate(bookingId)
            .orElseThrow(() -> new ResourceNotFoundException(BOOKING_NOT_FOUND_MESSAGE));
        Venue venue = venueAccessService.requireOwnedVenue(booking.getVenue().getId(), ownerId);
        ZoneId zoneId = ZoneId.of(venue.getTimezone());

        BookingStatus current = booking.getStatus();
        if (current == targetStatus) {
            return toOwnerBookingResponse(booking, zoneId);
        }
        if (current == BookingStatus.CANCELLED) {
            throw new ConflictException(ALREADY_CANCELLED_TRANSITION_MESSAGE);
        }
        if (current == BookingStatus.CONFIRMED) {
            if (targetStatus == BookingStatus.COMPLETED || targetStatus == BookingStatus.NO_SHOW) {
                Instant now = Instant.now(clock);
                if (now.isBefore(booking.getStartAt())) {
                    throw new ConflictException(BEFORE_START_TIME_MESSAGE);
                }
            }
            // CONFIRMED -> CANCELLED được phép bất cứ lúc nào và không đổi seenByOwner
        } else {
            // COMPLETED hoặc NO_SHOW chỉ được chuyển sang CONFIRMED hoặc qua lại giữa hai trạng thái này
            if (targetStatus == BookingStatus.CANCELLED) {
                throw new ConflictException(INVALID_STATUS_TRANSITION_MESSAGE);
            }
        }

        booking.setStatus(targetStatus);
        bookingRepository.saveAndFlush(booking);
        return toOwnerBookingResponse(booking, zoneId);
    }

    /**
     * Marks a booking as seen by the venue owner (idempotent).
     * Acquires a row lock on the booking so it does not race with concurrent cancellation.
     */
    @Transactional
    public void markBookingSeen(Long bookingId, Long ownerId) {
        applyTransactionLockTimeout();
        Booking booking = bookingRepository.findByIdForUpdate(bookingId)
            .orElseThrow(() -> new ResourceNotFoundException(BOOKING_NOT_FOUND_MESSAGE));
        venueAccessService.requireOwnedVenue(booking.getVenue().getId(), ownerId);
        if (!Boolean.TRUE.equals(booking.getSeenByOwner())) {
            booking.setSeenByOwner(Boolean.TRUE);
            bookingRepository.saveAndFlush(booking);
        }
    }

    /**
     * Counts unseen active bookings ({@code seen_by_owner = false AND end_at > now}) for an owned venue.
     */
    @Transactional(readOnly = true)
    public UnseenBookingCountResponse getUnseenBookingCount(Long venueId, Long ownerId) {
        Venue venue = venueAccessService.requireOwnedVenue(venueId, ownerId);
        List<Object[]> rows = bookingRepository.aggregateUnseenActiveByVenueId(venue.getId(), Instant.now(clock));
        if (rows.isEmpty()) {
            return new UnseenBookingCountResponse(0L, null);
        }
        Object[] row = rows.getFirst();
        long count = row[0] == null ? 0L : ((Number) row[0]).longValue();
        Instant since = count == 0L ? null : (Instant) row[1];
        return new UnseenBookingCountResponse(count, since);
    }

    /**
     * Tạo lịch đặt sân thủ công cho chủ sân (nguồn {@code PHONE}, {@code seen_by_owner = true}).
     *
     * <p>Không áp dụng {@code minNoticeMin}, {@code maxAdvanceDays} và {@code maxPendingPerPhone};
     * cho phép đặt lượt đang diễn ra ({@code endAt > now}). Không ghi log {@code cancelToken},
     * tên khách hoặc số điện thoại.
     */
    @Transactional
    public CreateManualBookingResponse createManualBooking(
        Long venueId,
        Long ownerId,
        CreateManualBookingRequest request
    ) {
        applyTransactionLockTimeout();
        Venue venue = venueAccessService.requireOwnedVenue(venueId, ownerId);

        // Khóa bi quan theo từng sân (SELECT ... FOR UPDATE) để tránh deadlock GiST (40P01)
        // khi tạo lịch thủ công đua nhau với đặt online hoặc với một request thủ công khác.
        Pitch pitch = pitchRepository.findByIdAndVenueIdForUpdate(request.pitchId(), venue.getId())
            .filter(p -> Boolean.TRUE.equals(p.getActive()))
            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy sân phù hợp"));

        ZoneId zoneId = ZoneId.of(venue.getTimezone());
        Instant now = Instant.now(clock);
        int stepMin = venue.getSlotStepMin();
        int durationMin = request.durationMin();
        Instant startAt = request.startAt();
        ZonedDateTime startZdt = startAt.atZone(zoneId);
        LocalDate bookingDate = startZdt.toLocalDate();

        validateManualBookingWindow(venue, startAt, startZdt, bookingDate, now, durationMin, stepMin, zoneId);

        Instant endAt = startZdt.plusMinutes(durationMin).toInstant();
        Instant dayEnd = bookingDate.plusDays(1).atStartOfDay(zoneId).toInstant();

        if (closureRepository.existsOverlappingByPitchId(pitch.getId(), startAt, endAt)) {
            throw new ConflictException(OVERLAP_CLOSURE_MESSAGE);
        }
        if (bookingRepository.existsNonCancelledOverlappingByPitchId(pitch.getId(), startAt, endAt)) {
            throw new ConflictException(OVERLAP_BOOKING_MESSAGE);
        }

        List<PriceRuleSpec> ruleSpecs = priceRuleRepository.findByVenueIdAndPitchType(venue.getId(), pitch.getType())
            .stream()
            .map(BookingService::toPriceRuleSpec)
            .toList();

        PriceQuote quote;
        try {
            quote = PriceCalculator.calculate(pitch.getType(), startAt, endAt, zoneId, ruleSpecs);
        } catch (PriceNotAvailableException ex) {
            throw new ConflictException(OWNER_PRICE_NOT_AVAILABLE_MESSAGE);
        }

        String normalizedPhone = PhoneNumbers.normalize(request.phone());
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
        booking.setSource(BookingSource.PHONE);
        booking.setCancelToken(cancelToken);
        booking.setSeenByOwner(Boolean.TRUE);
        booking.setCreatedAt(now);

        bookingRepository.saveAndFlush(booking);

        TimeOfDay startTime = TimeOfDay.fromLocalTime(startZdt.toLocalTime());
        TimeOfDay endTime = resolveEndTime(endAt, dayEnd, zoneId);

        return new CreateManualBookingResponse(
            booking.getId(),
            cancelToken,
            pitch.getId(),
            pitch.getName(),
            startAt,
            endAt,
            startTime,
            endTime,
            quote.total(),
            BookingStatus.CONFIRMED,
            BookingSource.PHONE
        );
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
        applyTransactionLockTimeout();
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

    /**
     * Giới hạn thời gian chờ khóa hàng cho transaction hiện tại bằng {@code set_config(..., is_local=true)}
     * (tương đương {@code SET LOCAL lock_timeout}), bind tham số an toàn và tự reset khi kết thúc transaction.
     */
    private void applyTransactionLockTimeout() {
        long timeoutMs = Math.max(1L, bookingProperties.getLockTimeout().toMillis());
        entityManager.createNativeQuery("SELECT set_config('lock_timeout', :timeout, true)")
            .setParameter("timeout", timeoutMs + "ms")
            .getSingleResult();
    }

    private static String generateCancelToken() {
        byte[] bytes = new byte[CANCEL_TOKEN_BYTES];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /**
     * Xem chi tiết lượt đặt sân qua {@code cancelToken} (không cần đăng nhập).
     *
     * <p>Không ghi log {@code cancelToken}, tên khách hoặc số điện thoại.
     * Token sai định dạng hoặc không tồn tại đều trả cùng thông báo 404.
     */
    @Transactional(readOnly = true)
    public PublicBookingDetailResponse getPublicBookingByToken(String cancelToken) {
        if (!isValidCancelTokenFormat(cancelToken)) {
            throw new ResourceNotFoundException(BOOKING_NOT_FOUND_MESSAGE);
        }
        Booking booking = bookingRepository.findByCancelTokenWithVenueAndPitch(cancelToken)
            .orElseThrow(() -> new ResourceNotFoundException(BOOKING_NOT_FOUND_MESSAGE));
        return toPublicBookingDetailResponse(booking, Instant.now(clock));
    }

    /**
     * Hủy lượt đặt sân qua {@code cancelToken} với khóa hàng bi quan ({@code SELECT ... FOR UPDATE})
     * chỉ trên bảng {@code bookings} để tránh đua với việc chủ sân đổi trạng thái.
     *
     * <p>Idempotent khi trạng thái đã là {@code CANCELLED}. Không ghi log {@code cancelToken},
     * tên khách hoặc số điện thoại.
     */
    @Transactional
    public PublicBookingDetailResponse cancelPublicBooking(String cancelToken) {
        if (!isValidCancelTokenFormat(cancelToken)) {
            throw new ResourceNotFoundException(BOOKING_NOT_FOUND_MESSAGE);
        }
        applyTransactionLockTimeout();
        Booking booking = bookingRepository.findByCancelTokenForUpdate(cancelToken)
            .orElseThrow(() -> new ResourceNotFoundException(BOOKING_NOT_FOUND_MESSAGE));

        Instant now = Instant.now(clock);
        if (booking.getStatus() == BookingStatus.CANCELLED) {
            return toPublicBookingDetailResponse(booking, now);
        }
        if (booking.getStatus() != BookingStatus.CONFIRMED) {
            throw new ConflictException(BOOKING_NOT_CANCELLABLE_MESSAGE);
        }

        Venue venue = booking.getVenue();
        Instant cancelDeadline = booking.getStartAt().minus(Duration.ofHours(venue.getCancelBeforeHours()));
        if (now.isAfter(cancelDeadline)) {
            throw new CancelDeadlinePassedException(CANCEL_DEADLINE_PASSED_MESSAGE, venue.getPhone());
        }

        booking.setStatus(BookingStatus.CANCELLED);
        booking.setSeenByOwner(Boolean.FALSE);
        bookingRepository.saveAndFlush(booking);

        return toPublicBookingDetailResponse(booking, now);
    }

    private static boolean isValidCancelTokenFormat(String cancelToken) {
        return cancelToken != null && CANCEL_TOKEN_PATTERN.matcher(cancelToken).matches();
    }

    private static PublicBookingDetailResponse toPublicBookingDetailResponse(Booking booking, Instant now) {
        Venue venue = booking.getVenue();
        Pitch pitch = booking.getPitch();
        ZoneId zoneId = ZoneId.of(venue.getTimezone());
        Instant startAt = booking.getStartAt();
        Instant endAt = booking.getEndAt();
        ZonedDateTime startZdt = startAt.atZone(zoneId);
        LocalDate bookingDate = startZdt.toLocalDate();
        Instant dayEnd = bookingDate.plusDays(1).atStartOfDay(zoneId).toInstant();

        TimeOfDay startTime = TimeOfDay.fromLocalTime(startZdt.toLocalTime());
        TimeOfDay endTime = endAt.equals(dayEnd)
            ? TimeOfDay.END_OF_DAY
            : TimeOfDay.fromLocalTime(endAt.atZone(zoneId).toLocalTime());
        int durationMin = Math.toIntExact(Duration.between(startAt, endAt).toMinutes());
        Instant cancelDeadline = startAt.minus(Duration.ofHours(venue.getCancelBeforeHours()));

        boolean canCancel;
        CancelBlockedReason cancelBlockedReason;
        if (booking.getStatus() == BookingStatus.CANCELLED) {
            canCancel = false;
            cancelBlockedReason = CancelBlockedReason.ALREADY_CANCELLED;
        } else if (booking.getStatus() != BookingStatus.CONFIRMED) {
            canCancel = false;
            cancelBlockedReason = CancelBlockedReason.NOT_CANCELLABLE;
        } else if (now.isAfter(cancelDeadline)) {
            canCancel = false;
            cancelBlockedReason = CancelBlockedReason.DEADLINE_PASSED;
        } else {
            canCancel = true;
            cancelBlockedReason = null;
        }

        return new PublicBookingDetailResponse(
            booking.getStatus(),
            new PublicBookingDetailResponse.VenueInfo(
                venue.getName(),
                venue.getAddress(),
                venue.getPhone(),
                venue.getSlug()
            ),
            new PublicBookingDetailResponse.PitchInfo(pitch.getName(), pitch.getType()),
            startTime,
            endTime,
            startAt,
            endAt,
            durationMin,
            booking.getPrice(),
            booking.getCustomerName(),
            booking.getTeamName(),
            cancelDeadline,
            canCancel,
            cancelBlockedReason
        );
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

    private void validateManualBookingWindow(
        Venue venue,
        Instant startAt,
        ZonedDateTime startZdt,
        LocalDate bookingDate,
        Instant now,
        int durationMin,
        int stepMin,
        ZoneId zoneId
    ) {
        Map<String, String> errors = new LinkedHashMap<>();

        if (durationMin < stepMin || durationMin > MAX_MANUAL_DURATION_MIN) {
            errors.put(
                "durationMin",
                "Thời lượng phải từ " + stepMin + " đến " + MAX_MANUAL_DURATION_MIN + " phút"
            );
        } else if (durationMin % stepMin != 0) {
            errors.put("durationMin", "Thời lượng phải là bội số của bước khung giờ (" + stepMin + " phút)");
        }

        Instant candidateEnd = !errors.containsKey("durationMin")
            ? startZdt.plusMinutes(durationMin).toInstant()
            : null;

        if (candidateEnd != null && !candidateEnd.isAfter(now)) {
            errors.put("startAt", "Không thể đặt khung giờ đã kết thúc trong quá khứ");
        } else {
            validateOpeningHourAndGrid(venue, startAt, startZdt, bookingDate, candidateEnd, stepMin, zoneId, errors);
        }

        if (!errors.isEmpty()) {
            throw new FieldValidationException("Thông tin đặt sân không hợp lệ", errors);
        }
    }

    private void validateOpeningHourAndGrid(
        Venue venue,
        Instant startAt,
        ZonedDateTime startZdt,
        LocalDate bookingDate,
        Instant candidateEnd,
        int stepMin,
        ZoneId zoneId,
        Map<String, String> errors
    ) {
        short weekday = (short) bookingDate.getDayOfWeek().getValue();
        Optional<OpeningHour> openingHourOpt = openingHourRepository.findByVenueIdAndWeekday(venue.getId(), weekday);
        if (openingHourOpt.isEmpty()) {
            errors.put("startAt", "Sân nghỉ vào ngày này, vui lòng chọn ngày khác");
            return;
        }
        OpeningHour oh = openingHourOpt.get();
        ZonedDateTime openZdt = bookingDate
            .atTime(oh.getOpenTime().hour(), oh.getOpenTime().minute())
            .atZone(zoneId);
        ZonedDateTime closeZdt = oh.getCloseTime().isEndOfDay()
            ? bookingDate.plusDays(1).atStartOfDay(zoneId)
            : bookingDate.atTime(oh.getCloseTime().hour(), oh.getCloseTime().minute()).atZone(zoneId);

        if (startAt.isBefore(openZdt.toInstant())
            || (candidateEnd != null && candidateEnd.isAfter(closeZdt.toInstant()))) {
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

    private static TimeOfDay resolveEndTime(Instant endAt, Instant dayEnd, ZoneId zoneId) {
        return endAt.equals(dayEnd)
            ? TimeOfDay.END_OF_DAY
            : TimeOfDay.fromLocalTime(endAt.atZone(zoneId).toLocalTime());
    }

    private static OwnerBookingResponse toOwnerBookingResponse(Booking booking, ZoneId zoneId) {
        Instant startAt = booking.getStartAt();
        Instant endAt = booking.getEndAt();
        ZonedDateTime startZdt = startAt.atZone(zoneId);
        LocalDate bookingDate = startZdt.toLocalDate();
        Instant dayEnd = bookingDate.plusDays(1).atStartOfDay(zoneId).toInstant();
        TimeOfDay startTime = TimeOfDay.fromLocalTime(startZdt.toLocalTime());
        TimeOfDay endTime = resolveEndTime(endAt, dayEnd, zoneId);
        Boolean seen = booking.getSeenByOwner();

        return new OwnerBookingResponse(
            booking.getId(),
            booking.getVenue().getId(),
            booking.getPitch().getId(),
            booking.getPitch().getName(),
            booking.getPitch().getType(),
            booking.getCustomerName(),
            booking.getPhone(),
            booking.getTeamName(),
            startAt,
            endAt,
            booking.getPrice(),
            booking.getStatus(),
            booking.getSource(),
            seen,
            booking.getCreatedAt(),
            startTime,
            endTime,
            seen
        );
    }
}
