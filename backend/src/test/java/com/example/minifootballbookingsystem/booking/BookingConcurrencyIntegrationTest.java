package com.example.minifootballbookingsystem.booking;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.minifootballbookingsystem.TestcontainersConfiguration;
import com.example.minifootballbookingsystem.auth.entity.Role;
import com.example.minifootballbookingsystem.auth.entity.User;
import com.example.minifootballbookingsystem.auth.repository.UserRepository;
import com.example.minifootballbookingsystem.booking.entity.Booking;
import com.example.minifootballbookingsystem.booking.entity.BookingSource;
import com.example.minifootballbookingsystem.booking.entity.BookingStatus;
import com.example.minifootballbookingsystem.booking.repository.BookingRepository;
import com.example.minifootballbookingsystem.booking.service.BookingService;
import com.example.minifootballbookingsystem.common.exception.GlobalExceptionHandler;
import com.example.minifootballbookingsystem.common.time.TimeOfDay;
import com.example.minifootballbookingsystem.pitch.entity.OpeningHour;
import com.example.minifootballbookingsystem.pitch.entity.Pitch;
import com.example.minifootballbookingsystem.pitch.entity.PitchType;
import com.example.minifootballbookingsystem.pitch.repository.OpeningHourRepository;
import com.example.minifootballbookingsystem.pitch.repository.PitchRepository;
import com.example.minifootballbookingsystem.pricing.entity.PriceRule;
import com.example.minifootballbookingsystem.pricing.repository.PriceRuleRepository;
import com.example.minifootballbookingsystem.venue.entity.Venue;
import com.example.minifootballbookingsystem.venue.repository.VenueRepository;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import tools.jackson.databind.ObjectMapper;

/**
 * Concurrency integration tests (T13) verifying PostgreSQL {@code no_overlapping_bookings}
 * exclusion constraint under simultaneous real HTTP requests against Testcontainers.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "spring.datasource.hikari.maximum-pool-size=20"
)
@Import({TestcontainersConfiguration.class, BookingConcurrencyIntegrationTest.MutableClockConfig.class})
class BookingConcurrencyIntegrationTest {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    /** 2026-12-28 09:00 giờ Việt Nam (Thứ Hai). */
    private static final Instant DEFAULT_NOW = Instant.parse("2026-12-28T02:00:00Z");
    private static final LocalDate BASE_DATE = LocalDate.of(2026, 12, 29);
    private static final int ROUNDS = 5;

    static class MutableClock extends Clock {

        private final AtomicReference<Clock> delegate = new AtomicReference<>(
            Clock.fixed(DEFAULT_NOW, ZoneOffset.UTC)
        );

        void setFixed(Instant instant) {
            delegate.set(Clock.fixed(instant, ZoneOffset.UTC));
        }

        @Override
        public ZoneId getZone() {
            return delegate.get().getZone();
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return delegate.get().withZone(zone);
        }

        @Override
        public Instant instant() {
            return delegate.get().instant();
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class MutableClockConfig {

        @Bean
        @Primary
        MutableClock testClock() {
            return new MutableClock();
        }
    }

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MutableClock testClock;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private VenueRepository venueRepository;

    @Autowired
    private PitchRepository pitchRepository;

    @Autowired
    private OpeningHourRepository openingHourRepository;

    @Autowired
    private PriceRuleRepository priceRuleRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private GlobalExceptionHandler globalExceptionHandler;

    private HttpClient httpClient;

    private final List<Long> createdPriceRuleIds = new ArrayList<>();
    private final List<Long> createdOpeningHourIds = new ArrayList<>();
    private final List<Long> createdPitchIds = new ArrayList<>();
    private final List<Long> createdVenueIds = new ArrayList<>();
    private final List<Long> createdUserIds = new ArrayList<>();

    @BeforeEach
    void setUp() {
        testClock.setFixed(DEFAULT_NOW);
        httpClient = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    }

    @AfterEach
    void tearDown() {
        testClock.setFixed(DEFAULT_NOW);
        if (!createdVenueIds.isEmpty()) {
            List<Booking> bookings = bookingRepository.findAll().stream()
                .filter(b -> createdVenueIds.contains(b.getVenue().getId()))
                .toList();
            if (!bookings.isEmpty()) {
                bookingRepository.deleteAll(bookings);
            }
        }
        if (!createdPriceRuleIds.isEmpty()) {
            priceRuleRepository.deleteAllById(createdPriceRuleIds);
            createdPriceRuleIds.clear();
        }
        if (!createdOpeningHourIds.isEmpty()) {
            openingHourRepository.deleteAllById(createdOpeningHourIds);
            createdOpeningHourIds.clear();
        }
        if (!createdPitchIds.isEmpty()) {
            pitchRepository.deleteAllById(createdPitchIds);
            createdPitchIds.clear();
        }
        if (!createdVenueIds.isEmpty()) {
            venueRepository.deleteAllById(createdVenueIds);
            createdVenueIds.clear();
        }
        if (!createdUserIds.isEmpty()) {
            userRepository.deleteAllById(createdUserIds);
            createdUserIds.clear();
        }
    }

    private String uniqueSuffix() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private Venue createConfiguredVenue(String name) {
        User owner = new User(
            "conc-" + uniqueSuffix() + "@example.com",
            "$2a$10$dummyhashdummyhashdummyhashdummyhashdummyhashdummyha",
            Role.OWNER,
            "0901234567",
            DEFAULT_NOW
        );
        owner = userRepository.save(owner);
        createdUserIds.add(owner.getId());

        Venue venue = new Venue();
        venue.setOwner(owner);
        venue.setName(name);
        venue.setSlug("san-conc-" + uniqueSuffix());
        venue.setAddress("789 Đường Test Đồng Thời, TP.HCM");
        venue.setPhone("0901234567");
        venue.setTimezone("Asia/Ho_Chi_Minh");
        venue.setSlotStepMin(30);
        venue.setMinNoticeMin(60);
        venue.setMaxAdvanceDays(30);
        venue.setCancelBeforeHours(24);
        venue.setMaxPendingPerPhone(3);
        venue.setCreatedAt(DEFAULT_NOW);
        venue = venueRepository.save(venue);
        createdVenueIds.add(venue.getId());

        List<Integer> allWeekdays = List.of(1, 2, 3, 4, 5, 6, 7);
        for (int weekday : allWeekdays) {
            OpeningHour oh = new OpeningHour();
            oh.setVenue(venue);
            oh.setWeekday((short) weekday);
            oh.setOpenTime(TimeOfDay.parse("06:00"));
            oh.setCloseTime(TimeOfDay.parse("24:00"));
            createdOpeningHourIds.add(openingHourRepository.save(oh).getId());
        }

        PriceRule rule = new PriceRule();
        rule.setVenue(venue);
        rule.setPitchType(PitchType.FIVE);
        rule.setWeekdays(allWeekdays.stream().map(Integer::shortValue).toList());
        rule.setStartTime(TimeOfDay.parse("06:00"));
        rule.setEndTime(TimeOfDay.parse("24:00"));
        rule.setPricePerHour(300_000);
        rule.setLabel("Đồng giá");
        createdPriceRuleIds.add(priceRuleRepository.save(rule).getId());

        return venue;
    }

    private Pitch createPitch(Venue venue, String name) {
        Pitch pitch = new Pitch();
        pitch.setVenue(venue);
        pitch.setName(name);
        pitch.setType(PitchType.FIVE);
        pitch.setActive(true);
        Pitch saved = pitchRepository.save(pitch);
        createdPitchIds.add(saved.getId());
        return saved;
    }

    private static Instant vnTime(LocalDate date, int hour, int minute) {
        return date.atTime(hour, minute).atZone(VN_ZONE).toInstant();
    }

    private static String uniquePhone(int round, int index) {
        return String.format("09%08d", round * 100 + index + 1);
    }

    private HttpResponse<String> postBooking(String slug, long pitchId, Instant startAt, int durationMin, String name, String phone)
        throws Exception {
        String body = """
            {
              "pitchId": %d,
              "startAt": "%s",
              "durationMin": %d,
              "customerName": "%s",
              "phone": "%s"
            }
            """.formatted(pitchId, startAt.toString(), durationMin, name, phone);

        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create("http://localhost:" + port + "/api/public/venues/" + slug + "/bookings"))
            .timeout(Duration.ofSeconds(15))
            .header("Content-Type", "application/json; charset=utf-8")
            .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
            .build();

        return httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private List<HttpResponse<String>> runConcurrently(List<Callable<HttpResponse<String>>> tasks) throws Exception {
        int count = tasks.size();
        ExecutorService executor = Executors.newFixedThreadPool(count);
        CountDownLatch readyLatch = new CountDownLatch(count);
        CountDownLatch startLatch = new CountDownLatch(1);
        List<Future<HttpResponse<String>>> futures = new ArrayList<>(count);

        try {
            for (Callable<HttpResponse<String>> task : tasks) {
                futures.add(executor.submit(() -> {
                    readyLatch.countDown();
                    if (!startLatch.await(10, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Timeout khi chờ startLatch");
                    }
                    return task.call();
                }));
            }

            assertThat(readyLatch.await(10, TimeUnit.SECONDS))
                .as("Tất cả %d luồng phải sẵn sàng trước khi bắn đồng thời", count)
                .isTrue();
            startLatch.countDown();

            List<HttpResponse<String>> responses = new ArrayList<>(count);
            for (Future<HttpResponse<String>> future : futures) {
                responses.add(future.get(20, TimeUnit.SECONDS));
            }
            return responses;
        } finally {
            executor.shutdownNow();
            executor.awaitTermination(5, TimeUnit.SECONDS);
        }
    }

    @Test
    void samePitchSameSlot_12ConcurrentRequests_exactlyOne201AndEleven409_repeated5Times() throws Exception {
        Venue venue = createConfiguredVenue("Sân Đua 12 Request Cùng Giờ");
        Pitch pitch = createPitch(venue, "Sân 5A");

        for (int round = 0; round < ROUNDS; round++) {
            LocalDate date = BASE_DATE.plusDays(round);
            Instant startAt = vnTime(date, 18, 0);
            int currentRound = round;

            List<Callable<HttpResponse<String>>> tasks = new ArrayList<>();
            for (int i = 0; i < 12; i++) {
                int idx = i;
                tasks.add(() -> postBooking(
                    venue.getSlug(),
                    pitch.getId(),
                    startAt,
                    90,
                    "Khách Đua " + currentRound + "-" + idx,
                    uniquePhone(currentRound, idx)
                ));
            }

            List<HttpResponse<String>> responses = runConcurrently(tasks);
            long createdCount = responses.stream().filter(r -> r.statusCode() == 201).count();
            long conflictCount = responses.stream().filter(r -> r.statusCode() == 409).count();
            long error500Count = responses.stream().filter(r -> r.statusCode() >= 500).count();

            assertThat(error500Count).as("Vòng %d không được có 5xx", round).isZero();
            assertThat(createdCount).as("Vòng %d phải có đúng 1 lượt 201", round).isEqualTo(1);
            assertThat(conflictCount).as("Vòng %d phải có đúng 11 lượt 409", round).isEqualTo(11);

            Instant dayStart = date.atStartOfDay(VN_ZONE).toInstant();
            Instant dayEnd = date.plusDays(1).atStartOfDay(VN_ZONE).toInstant();
            List<Booking> persisted = bookingRepository.findNonCancelledOverlappingByPitchIds(
                List.of(pitch.getId()), dayStart, dayEnd
            );
            assertThat(persisted).as("Vòng %d DB phải có đúng 1 booking", round).hasSize(1);
        }
    }

    @Test
    void samePitchOverlappingDifferentStarts_12ConcurrentRequests_noPairwiseOverlapInDb_repeated5Times() throws Exception {
        Venue venue = createConfiguredVenue("Sân Đua 12 Request Chồng Giờ");
        Pitch pitch = createPitch(venue, "Sân 5A");

        for (int round = 0; round < ROUNDS; round++) {
            LocalDate date = BASE_DATE.plusDays(round);
            Instant start1800 = vnTime(date, 18, 0); // 18:00-19:30
            Instant start1900 = vnTime(date, 19, 0); // 19:00-20:30 (chồng ở 19:00-19:30)
            int currentRound = round;

            List<Callable<HttpResponse<String>>> tasks = new ArrayList<>();
            for (int i = 0; i < 12; i++) {
                int idx = i;
                Instant startAt = (i % 2 == 0) ? start1800 : start1900;
                tasks.add(() -> postBooking(
                    venue.getSlug(),
                    pitch.getId(),
                    startAt,
                    90,
                    "Khách Chồng " + currentRound + "-" + idx,
                    uniquePhone(currentRound, idx)
                ));
            }

            List<HttpResponse<String>> responses = runConcurrently(tasks);
            long createdCount = responses.stream().filter(r -> r.statusCode() == 201).count();
            long conflictCount = responses.stream().filter(r -> r.statusCode() == 409).count();

            assertThat(responses.stream().map(HttpResponse::statusCode))
                .as("Vòng %d chỉ được trả 201 hoặc 409 (không 500)", round)
                .allMatch(code -> code == 201 || code == 409);
            assertThat(createdCount).as("Vòng %d phải có ít nhất 1 lượt 201", round).isGreaterThanOrEqualTo(1);
            assertThat(createdCount + conflictCount).isEqualTo(12);

            Instant dayStart = date.atStartOfDay(VN_ZONE).toInstant();
            Instant dayEnd = date.plusDays(1).atStartOfDay(VN_ZONE).toInstant();
            List<Booking> persisted = bookingRepository.findNonCancelledOverlappingByPitchIds(
                List.of(pitch.getId()), dayStart, dayEnd
            );
            assertThat(persisted).hasSize((int) createdCount);

            // Kiểm tra không có cặp booking nào trong DB chồng giờ nhau
            for (int i = 0; i < persisted.size(); i++) {
                Booking a = persisted.get(i);
                for (int j = i + 1; j < persisted.size(); j++) {
                    Booking b = persisted.get(j);
                    boolean overlaps = a.getStartAt().isBefore(b.getEndAt()) && b.getStartAt().isBefore(a.getEndAt());
                    assertThat(overlaps)
                        .as("Vòng %d: booking %d và %d không được chồng giờ", round, a.getId(), b.getId())
                        .isFalse();
                }
            }
        }
    }

    @Test
    void differentPitchesSameSlot_6ConcurrentRequests_allSixReturn201_repeated5Times() throws Exception {
        Venue venue = createConfiguredVenue("Sân Đua 6 Sân Khác Nhau");
        List<Pitch> pitches = new ArrayList<>();
        for (int p = 1; p <= 6; p++) {
            pitches.add(createPitch(venue, "Sân 5-" + p));
        }
        List<Long> pitchIds = pitches.stream().map(Pitch::getId).toList();

        for (int round = 0; round < ROUNDS; round++) {
            LocalDate date = BASE_DATE.plusDays(round);
            Instant startAt = vnTime(date, 18, 0);
            int currentRound = round;

            List<Callable<HttpResponse<String>>> tasks = new ArrayList<>();
            for (int i = 0; i < 6; i++) {
                int idx = i;
                Pitch targetPitch = pitches.get(i);
                tasks.add(() -> postBooking(
                    venue.getSlug(),
                    targetPitch.getId(),
                    startAt,
                    90,
                    "Khách Sân " + currentRound + "-" + idx,
                    uniquePhone(currentRound, idx)
                ));
            }

            List<HttpResponse<String>> responses = runConcurrently(tasks);
            assertThat(responses.stream().map(HttpResponse::statusCode))
                .as("Vòng %d cả 6 sân khác nhau phải trả 201", round)
                .containsOnly(201);

            Instant dayStart = date.atStartOfDay(VN_ZONE).toInstant();
            Instant dayEnd = date.plusDays(1).atStartOfDay(VN_ZONE).toInstant();
            List<Booking> persisted = bookingRepository.findNonCancelledOverlappingByPitchIds(pitchIds, dayStart, dayEnd);
            assertThat(persisted).hasSize(6);
        }
    }

    @Test
    void adjacentSlotsSamePitch_3ConcurrentRequests_allThreeReturn201_repeated5Times() throws Exception {
        Venue venue = createConfiguredVenue("Sân Đua 3 Khung Chạm Sát");
        Pitch pitch = createPitch(venue, "Sân 5A");

        for (int round = 0; round < ROUNDS; round++) {
            LocalDate date = BASE_DATE.plusDays(round);
            List<Instant> starts = List.of(
                vnTime(date, 18, 0),
                vnTime(date, 19, 0),
                vnTime(date, 20, 0)
            );
            int currentRound = round;

            List<Callable<HttpResponse<String>>> tasks = new ArrayList<>();
            for (int i = 0; i < starts.size(); i++) {
                int idx = i;
                Instant startAt = starts.get(i);
                tasks.add(() -> postBooking(
                    venue.getSlug(),
                    pitch.getId(),
                    startAt,
                    60,
                    "Khách Liền Kề " + currentRound + "-" + idx,
                    uniquePhone(currentRound, idx)
                ));
            }

            List<HttpResponse<String>> responses = runConcurrently(tasks);
            assertThat(responses.stream().map(HttpResponse::statusCode))
                .as("Vòng %d cả 3 khung chạm sát phải trả 201", round)
                .containsOnly(201);

            Instant dayStart = date.atStartOfDay(VN_ZONE).toInstant();
            Instant dayEnd = date.plusDays(1).atStartOfDay(VN_ZONE).toInstant();
            List<Booking> persisted = bookingRepository.findNonCancelledOverlappingByPitchIds(
                List.of(pitch.getId()), dayStart, dayEnd
            );
            assertThat(persisted).hasSize(3);
            assertThat(persisted.stream().map(Booking::getStartAt))
                .containsExactlyInAnyOrderElementsOf(starts);
        }
    }

    @Test
    void concurrentRace409MessageMatchesSequential409Message_repeated5Times() throws Exception {
        Venue venue = createConfiguredVenue("Sân Kiểm Thông Báo 409");
        Pitch pitch = createPitch(venue, "Sân 5A");

        for (int round = 0; round < ROUNDS; round++) {
            LocalDate date = BASE_DATE.plusDays(round);
            Instant startAt = vnTime(date, 18, 0);
            int currentRound = round;

            List<Callable<HttpResponse<String>>> tasks = new ArrayList<>();
            for (int i = 0; i < 12; i++) {
                int idx = i;
                tasks.add(() -> postBooking(
                    venue.getSlug(),
                    pitch.getId(),
                    startAt,
                    90,
                    "Khách Message " + currentRound + "-" + idx,
                    uniquePhone(currentRound, idx)
                ));
            }

            List<HttpResponse<String>> concurrentResponses = runConcurrently(tasks);
            long createdCount = concurrentResponses.stream().filter(r -> r.statusCode() == 201).count();
            List<HttpResponse<String>> concurrentConflicts = concurrentResponses.stream()
                .filter(r -> r.statusCode() == 409)
                .toList();
            assertThat(createdCount).isEqualTo(1);
            assertThat(concurrentConflicts).hasSize(11);

            // Gửi thêm 1 request tuần tự để lấy thông báo 409 tuần tự chuẩn
            HttpResponse<String> sequentialConflict = postBooking(
                venue.getSlug(),
                pitch.getId(),
                startAt,
                90,
                "Khách Tuần Tự " + currentRound,
                uniquePhone(currentRound, 99)
            );
            assertThat(sequentialConflict.statusCode()).isEqualTo(409);
            String sequentialDetail = objectMapper.readTree(sequentialConflict.body()).get("detail").asString();
            assertThat(sequentialDetail).isEqualTo(BookingService.OVERLAP_BOOKING_MESSAGE);

            for (HttpResponse<String> conflict : concurrentConflicts) {
                String concurrentDetail = objectMapper.readTree(conflict.body()).get("detail").asString();
                assertThat(concurrentDetail)
                    .as("Vòng %d: thông báo 409 đồng thời phải giống 409 tuần tự", round)
                    .isEqualTo(sequentialDetail);
            }
        }

        // Xác minh thêm đường 409 trực tiếp từ constraint no_overlapping_bookings qua GlobalExceptionHandler
        LocalDate directDate = BASE_DATE;
        Booking dup = new Booking();
        dup.setVenue(venue);
        dup.setPitch(pitch);
        dup.setCustomerName("Khách Bypass Service");
        dup.setPhone("0999888777");
        dup.setStartAt(vnTime(directDate, 18, 0));
        dup.setEndAt(vnTime(directDate, 19, 30));
        dup.setPrice(450_000);
        dup.setStatus(BookingStatus.CONFIRMED);
        dup.setSource(BookingSource.ONLINE);
        dup.setCancelToken("dup-" + UUID.randomUUID());
        dup.setSeenByOwner(false);
        dup.setCreatedAt(DEFAULT_NOW);

        DataIntegrityViolationException dbEx = null;
        try {
            bookingRepository.saveAndFlush(dup);
        } catch (DataIntegrityViolationException ex) {
            dbEx = ex;
        }
        assertThat(dbEx).as("Chèn trùng trực tiếp phải bị DB chặn bằng no_overlapping_bookings").isNotNull();
        ProblemDetail problem = globalExceptionHandler.handleDataIntegrity(dbEx);
        assertThat(problem.getStatus()).isEqualTo(HttpStatus.CONFLICT.value());
        assertThat(problem.getDetail()).isEqualTo(BookingService.OVERLAP_BOOKING_MESSAGE);
    }
}
