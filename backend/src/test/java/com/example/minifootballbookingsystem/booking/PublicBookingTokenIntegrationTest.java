package com.example.minifootballbookingsystem.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.example.minifootballbookingsystem.TestcontainersConfiguration;
import com.example.minifootballbookingsystem.auth.entity.Role;
import com.example.minifootballbookingsystem.auth.entity.User;
import com.example.minifootballbookingsystem.auth.repository.UserRepository;
import com.example.minifootballbookingsystem.booking.entity.Booking;
import com.example.minifootballbookingsystem.booking.entity.BookingSource;
import com.example.minifootballbookingsystem.booking.entity.BookingStatus;
import com.example.minifootballbookingsystem.booking.repository.BookingRepository;
import com.example.minifootballbookingsystem.booking.service.BookingService;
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
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, PublicBookingTokenIntegrationTest.MutableClockConfig.class})
class PublicBookingTokenIntegrationTest {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    /** 2026-12-28 09:00 giờ Việt Nam (Thứ Hai). */
    private static final Instant DEFAULT_NOW = Instant.parse("2026-12-28T02:00:00Z");
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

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
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MutableClock testClock;

    @Autowired
    private JdbcTemplate jdbcTemplate;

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

    private final List<Long> createdPriceRuleIds = new ArrayList<>();
    private final List<Long> createdOpeningHourIds = new ArrayList<>();
    private final List<Long> createdPitchIds = new ArrayList<>();
    private final List<Long> createdVenueIds = new ArrayList<>();
    private final List<Long> createdUserIds = new ArrayList<>();

    @BeforeEach
    void setUp() {
        testClock.setFixed(DEFAULT_NOW);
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

    private static String uniqueSuffix() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private static String randomCancelToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static Instant vnTime(LocalDate date, int hour, int minute) {
        return date.atTime(hour, minute).atZone(VN_ZONE).toInstant();
    }

    private Venue createVenue(int cancelBeforeHours) {
        User owner = new User(
            "tok-" + uniqueSuffix() + "@example.com",
            "$2a$10$dummyhashdummyhashdummyhashdummyhashdummyhashdummyha",
            Role.OWNER,
            "0901000000",
            DEFAULT_NOW
        );
        owner = userRepository.save(owner);
        createdUserIds.add(owner.getId());

        Venue venue = new Venue();
        venue.setOwner(owner);
        venue.setName("Sân Bóng Mini Token Test");
        venue.setSlug("san-tok-" + uniqueSuffix());
        venue.setAddress("100 Đường Lê Lợi, Q1, TP.HCM");
        venue.setPhone("0901111111");
        venue.setTimezone("Asia/Ho_Chi_Minh");
        venue.setSlotStepMin(30);
        venue.setMinNoticeMin(60);
        venue.setMaxAdvanceDays(30);
        venue.setCancelBeforeHours(cancelBeforeHours);
        venue.setMaxPendingPerPhone(3);
        venue.setCreatedAt(DEFAULT_NOW);
        venue = venueRepository.save(venue);
        createdVenueIds.add(venue.getId());

        // Mở cửa Thứ Hai (1) & Thứ Ba (2) 06:00-24:00
        for (int weekday : List.of(1, 2)) {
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
        rule.setWeekdays(List.of((short) 1, (short) 2));
        rule.setStartTime(TimeOfDay.parse("06:00"));
        rule.setEndTime(TimeOfDay.parse("24:00"));
        rule.setPricePerHour(400_000);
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

    private Booking createBooking(
        Venue venue,
        Pitch pitch,
        Instant startAt,
        Instant endAt,
        BookingStatus status,
        boolean seenByOwner,
        String customerName,
        String customerPhone,
        String teamName
    ) {
        Booking booking = new Booking();
        booking.setVenue(venue);
        booking.setPitch(pitch);
        booking.setCustomerName(customerName);
        booking.setPhone(customerPhone);
        booking.setTeamName(teamName);
        booking.setStartAt(startAt);
        booking.setEndAt(endAt);
        booking.setPrice(600_000);
        booking.setStatus(status);
        booking.setSource(BookingSource.ONLINE);
        booking.setCancelToken(randomCancelToken());
        booking.setSeenByOwner(seenByOwner);
        booking.setCreatedAt(DEFAULT_NOW);
        return bookingRepository.saveAndFlush(booking);
    }

    private static List<String> startTimes(JsonNode pitchNode) {
        List<String> times = new ArrayList<>();
        for (JsonNode slot : pitchNode.get("slots")) {
            times.add(slot.get("startTime").asString());
        }
        return times;
    }

    @Test
    void getBookingByToken_returnsCompleteDetail_andHidesSensitiveFieldsAndLogs() throws Exception {
        Venue venue = createVenue(24);
        Pitch pitch = createPitch(venue, "Sân 5A");
        LocalDate tuesday = LocalDate.of(2026, 12, 29);

        Booking booking = createBooking(
            venue,
            pitch,
            vnTime(tuesday, 22, 30),
            tuesday.plusDays(1).atStartOfDay(VN_ZONE).toInstant(),
            BookingStatus.CONFIRMED,
            true,
            "Nguyễn Bảo Mật",
            "0988777666",
            "FC Bảo Mật"
        );

        Logger appLogger = (Logger) LoggerFactory.getLogger("com.example.minifootballbookingsystem");
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        appLogger.addAppender(appender);

        try {
            MvcResult result = mockMvc.perform(get("/api/public/bookings/{cancelToken}", booking.getCancelToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.venue.name").value("Sân Bóng Mini Token Test"))
                .andExpect(jsonPath("$.venue.address").value("100 Đường Lê Lợi, Q1, TP.HCM"))
                .andExpect(jsonPath("$.venue.phone").value("0901111111"))
                .andExpect(jsonPath("$.venue.slug").value(venue.getSlug()))
                .andExpect(jsonPath("$.pitch.name").value("Sân 5A"))
                .andExpect(jsonPath("$.pitch.type").value("FIVE"))
                .andExpect(jsonPath("$.startTime").value("22:30"))
                .andExpect(jsonPath("$.endTime").value("24:00"))
                .andExpect(jsonPath("$.durationMin").value(90))
                .andExpect(jsonPath("$.price").value(600_000))
                .andExpect(jsonPath("$.customerName").value("Nguyễn Bảo Mật"))
                .andExpect(jsonPath("$.teamName").value("FC Bảo Mật"))
                .andExpect(jsonPath("$.canCancel").value(true))
                .andExpect(jsonPath("$.cancelBlockedReason").isEmpty())
                .andReturn();

            String rawBody = result.getResponse().getContentAsString();
            JsonNode json = objectMapper.readTree(rawBody);
            assertThat(Instant.parse(json.get("cancelDeadline").asString()))
                .isEqualTo(booking.getStartAt().minus(Duration.ofHours(24)));

            assertThat(rawBody)
                .doesNotContain("bookingId")
                .doesNotContain("\"id\":")
                .doesNotContain("ownerId")
                .doesNotContain("cancelToken")
                .doesNotContain(booking.getCancelToken())
                .doesNotContain("0988777666");

            String logs = appender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .reduce("", (a, b) -> a + "\n" + b);
            assertThat(logs)
                .doesNotContain(booking.getCancelToken())
                .doesNotContain("Nguyễn Bảo Mật")
                .doesNotContain("0988777666");
        } finally {
            appLogger.detachAppender(appender);
            appender.stop();
        }
    }

    @Test
    void unknownTokenAndMalformedTokenReturnSame404Message() throws Exception {
        List<String> tokens = List.of(
            randomCancelToken(),
            "short",
            "bad$token!12345678",
            "a".repeat(65)
        );

        for (String token : tokens) {
            MvcResult getRes = mockMvc.perform(get("/api/public/bookings/{cancelToken}", token))
                .andExpect(status().isNotFound())
                .andReturn();
            String getDetail = objectMapper.readTree(getRes.getResponse().getContentAsString())
                .get("detail").asString();
            assertThat(getDetail).isEqualTo(BookingService.BOOKING_NOT_FOUND_MESSAGE);

            MvcResult postRes = mockMvc.perform(post("/api/public/bookings/{cancelToken}/cancel", token))
                .andExpect(status().isNotFound())
                .andReturn();
            String postDetail = objectMapper.readTree(postRes.getResponse().getContentAsString())
                .get("detail").asString();
            assertThat(postDetail).isEqualTo(BookingService.BOOKING_NOT_FOUND_MESSAGE);
        }
    }

    @Test
    void cancelBookingSuccess_setsCancelledAndSeenFalse_restoresAvailability_andSecondCancelIsIdempotent()
        throws Exception {
        Venue venue = createVenue(24);
        Pitch pitch = createPitch(venue, "Sân 5A");
        LocalDate tuesday = LocalDate.of(2026, 12, 29);

        Booking booking = createBooking(
            venue,
            pitch,
            vnTime(tuesday, 18, 0),
            vnTime(tuesday, 19, 30),
            BookingStatus.CONFIRMED,
            true,
            "Trần Văn An",
            "0902333444",
            null
        );

        // Trước khi hủy: availability không còn slot 18:00
        MvcResult beforeAvail = mockMvc.perform(get("/api/public/venues/{slug}/availability", venue.getSlug())
                .param("date", tuesday.toString())
                .param("durationMin", "90"))
            .andExpect(status().isOk())
            .andReturn();
        assertThat(startTimes(objectMapper.readTree(beforeAvail.getResponse().getContentAsString())
            .get("pitches").get(0))).doesNotContain("18:00");

        // Hủy lần 1 -> 200, CANCELLED, seen_by_owner = false
        mockMvc.perform(post("/api/public/bookings/{cancelToken}/cancel", booking.getCancelToken()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("CANCELLED"))
            .andExpect(jsonPath("$.canCancel").value(false))
            .andExpect(jsonPath("$.cancelBlockedReason").value("ALREADY_CANCELLED"));

        Booking afterFirstCancel = bookingRepository.findById(booking.getId()).orElseThrow();
        assertThat(afterFirstCancel.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(afterFirstCancel.getSeenByOwner()).isFalse();

        // Sau khi hủy: slot 18:00 được trả lại trong availability
        MvcResult afterAvail = mockMvc.perform(get("/api/public/venues/{slug}/availability", venue.getSlug())
                .param("date", tuesday.toString())
                .param("durationMin", "90"))
            .andExpect(status().isOk())
            .andReturn();
        assertThat(startTimes(objectMapper.readTree(afterAvail.getResponse().getContentAsString())
            .get("pitches").get(0))).contains("18:00");

        // Đánh dấu đã xem lại để kiểm chứng hủy lần 2 là idempotent (không ghi DB)
        jdbcTemplate.update("UPDATE bookings SET seen_by_owner = TRUE WHERE id = ?", booking.getId());
        String ctidBeforeSecond = jdbcTemplate.queryForObject(
            "SELECT ctid::text FROM bookings WHERE id = ?", String.class, booking.getId()
        );

        mockMvc.perform(post("/api/public/bookings/{cancelToken}/cancel", booking.getCancelToken()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("CANCELLED"))
            .andExpect(jsonPath("$.canCancel").value(false))
            .andExpect(jsonPath("$.cancelBlockedReason").value("ALREADY_CANCELLED"));

        String ctidAfterSecond = jdbcTemplate.queryForObject(
            "SELECT ctid::text FROM bookings WHERE id = ?", String.class, booking.getId()
        );
        Boolean seenAfterSecond = jdbcTemplate.queryForObject(
            "SELECT seen_by_owner FROM bookings WHERE id = ?", Boolean.class, booking.getId()
        );
        assertThat(ctidAfterSecond).isEqualTo(ctidBeforeSecond);
        assertThat(seenAfterSecond).isTrue();
    }

    @Test
    void cancelDeadlineBoundary_oneMinuteBeforeAllowed_oneMinuteAfterReturns409WithVenuePhone() throws Exception {
        Venue venue = createVenue(24);
        Pitch pitch = createPitch(venue, "Sân 5A");
        LocalDate tuesday = LocalDate.of(2026, 12, 29);

        // Bắt đầu 18:00 ngày 29/12, cancelBeforeHours = 24 -> hạn hủy 18:00 ngày 28/12
        Booking booking = createBooking(
            venue,
            pitch,
            vnTime(tuesday, 18, 0),
            vnTime(tuesday, 19, 30),
            BookingStatus.CONFIRMED,
            true,
            "Lê Minh",
            "0903444555",
            null
        );
        Instant deadline = booking.getStartAt().minus(Duration.ofHours(24));

        // Quá hạn 1 phút -> GET báo DEADLINE_PASSED, POST -> 409 kèm venuePhone
        testClock.setFixed(deadline.plus(Duration.ofMinutes(1)));
        mockMvc.perform(get("/api/public/bookings/{cancelToken}", booking.getCancelToken()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.canCancel").value(false))
            .andExpect(jsonPath("$.cancelBlockedReason").value("DEADLINE_PASSED"));

        mockMvc.perform(post("/api/public/bookings/{cancelToken}/cancel", booking.getCancelToken()))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.detail").value(BookingService.CANCEL_DEADLINE_PASSED_MESSAGE))
            .andExpect(jsonPath("$.venuePhone").value("0901111111"));

        assertThat(bookingRepository.findById(booking.getId()).orElseThrow().getStatus())
            .isEqualTo(BookingStatus.CONFIRMED);

        // Còn 1 phút trước hạn -> GET canCancel = true, POST -> 200 CANCELLED
        testClock.setFixed(deadline.minus(Duration.ofMinutes(1)));
        mockMvc.perform(get("/api/public/bookings/{cancelToken}", booking.getCancelToken()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.canCancel").value(true))
            .andExpect(jsonPath("$.cancelBlockedReason").isEmpty());

        mockMvc.perform(post("/api/public/bookings/{cancelToken}/cancel", booking.getCancelToken()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    void nonCancellableStatuses_completedAndNoShow_return409AndBlockedReason() throws Exception {
        Venue venue = createVenue(24);
        Pitch pitch = createPitch(venue, "Sân 5A");
        LocalDate tuesday = LocalDate.of(2026, 12, 29);

        Booking completed = createBooking(
            venue, pitch, vnTime(tuesday, 8, 0), vnTime(tuesday, 9, 0),
            BookingStatus.COMPLETED, true, "Khách Đã Đá", "0904555666", null
        );
        Booking noShow = createBooking(
            venue, pitch, vnTime(tuesday, 10, 0), vnTime(tuesday, 11, 0),
            BookingStatus.NO_SHOW, true, "Khách Bùng", "0905666777", null
        );

        for (Booking b : List.of(completed, noShow)) {
            mockMvc.perform(get("/api/public/bookings/{cancelToken}", b.getCancelToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canCancel").value(false))
                .andExpect(jsonPath("$.cancelBlockedReason").value("NOT_CANCELLABLE"));

            mockMvc.perform(post("/api/public/bookings/{cancelToken}/cancel", b.getCancelToken()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(BookingService.BOOKING_NOT_CANCELLABLE_MESSAGE));
        }
    }

    @Test
    void canCancelAndBlockedReasonCoverAllStates() throws Exception {
        Venue venue = createVenue(24);
        Pitch pitch = createPitch(venue, "Sân 5A");
        LocalDate tuesday = LocalDate.of(2026, 12, 29);

        Booking confirmed = createBooking(
            venue, pitch, vnTime(tuesday, 18, 0), vnTime(tuesday, 19, 30),
            BookingStatus.CONFIRMED, true, "Khách C", "0906777888", null
        );
        Instant deadline = confirmed.getStartAt().minus(Duration.ofHours(24));

        // CONFIRMED trước hạn -> true / null
        testClock.setFixed(deadline.minus(Duration.ofMinutes(10)));
        mockMvc.perform(get("/api/public/bookings/{cancelToken}", confirmed.getCancelToken()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.canCancel").value(true))
            .andExpect(jsonPath("$.cancelBlockedReason").isEmpty());

        // CONFIRMED đúng ngay mốc hạn (now == cancelDeadline) -> true / null
        testClock.setFixed(deadline);
        mockMvc.perform(get("/api/public/bookings/{cancelToken}", confirmed.getCancelToken()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.canCancel").value(true))
            .andExpect(jsonPath("$.cancelBlockedReason").isEmpty());

        // CONFIRMED quá hạn -> false / DEADLINE_PASSED
        testClock.setFixed(deadline.plusSeconds(1));
        mockMvc.perform(get("/api/public/bookings/{cancelToken}", confirmed.getCancelToken()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.canCancel").value(false))
            .andExpect(jsonPath("$.cancelBlockedReason").value("DEADLINE_PASSED"));

        // CANCELLED -> false / ALREADY_CANCELLED
        Booking cancelled = createBooking(
            venue, pitch, vnTime(tuesday, 12, 0), vnTime(tuesday, 13, 0),
            BookingStatus.CANCELLED, true, "Khách Hủy", "0907888999", null
        );
        mockMvc.perform(get("/api/public/bookings/{cancelToken}", cancelled.getCancelToken()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.canCancel").value(false))
            .andExpect(jsonPath("$.cancelBlockedReason").value("ALREADY_CANCELLED"));
    }

    @Test
    void concurrentDoubleCancel_bothReturn200_andDbTransitionsExactlyOnce() throws Exception {
        Venue venue = createVenue(24);
        Pitch pitch = createPitch(venue, "Sân 5A");
        LocalDate tuesday = LocalDate.of(2026, 12, 29);

        Booking booking = createBooking(
            venue, pitch, vnTime(tuesday, 18, 0), vnTime(tuesday, 19, 30),
            BookingStatus.CONFIRMED, true, "Khách Đua Hủy", "0908999000", null
        );

        String ctidBefore = jdbcTemplate.queryForObject(
            "SELECT ctid::text FROM bookings WHERE id = ?", String.class, booking.getId()
        );
        int[] beforeParts = parseCtid(ctidBefore);

        HttpClient client = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(10))
            .build();
        URI cancelUri = URI.create("http://localhost:" + port + "/api/public/bookings/" + booking.getCancelToken() + "/cancel");

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<HttpResponse<String>>> futures = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    if (!start.await(10, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Timeout chờ startLatch");
                    }
                    HttpRequest req = HttpRequest.newBuilder()
                        .uri(cancelUri)
                        .timeout(Duration.ofSeconds(15))
                        .POST(HttpRequest.BodyPublishers.ofString("", StandardCharsets.UTF_8))
                        .build();
                    return client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                }));
            }

            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            for (Future<HttpResponse<String>> f : futures) {
                HttpResponse<String> res = f.get(20, TimeUnit.SECONDS);
                assertThat(res.statusCode()).isEqualTo(200);
                JsonNode json = objectMapper.readTree(res.body());
                assertThat(json.get("status").asString()).isEqualTo("CANCELLED");
                assertThat(json.get("canCancel").asBoolean()).isFalse();
                assertThat(json.get("cancelBlockedReason").asString()).isEqualTo("ALREADY_CANCELLED");
            }
        } finally {
            executor.shutdownNow();
            executor.awaitTermination(5, TimeUnit.SECONDS);
        }

        Booking after = bookingRepository.findById(booking.getId()).orElseThrow();
        assertThat(after.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(after.getSeenByOwner()).isFalse();

        String ctidAfter = jdbcTemplate.queryForObject(
            "SELECT ctid::text FROM bookings WHERE id = ?", String.class, booking.getId()
        );
        int[] afterParts = parseCtid(ctidAfter);
        assertThat(afterParts[0]).isEqualTo(beforeParts[0]);
        assertThat(afterParts[1] - beforeParts[1])
            .as("DB chỉ được UPDATE chuyển trạng thái đúng 1 lần (ctid %s -> %s)", ctidBefore, ctidAfter)
            .isEqualTo(1);
    }

    private static int[] parseCtid(String ctid) {
        String inner = ctid.replace("(", "").replace(")", "");
        String[] parts = inner.split(",");
        return new int[]{Integer.parseInt(parts[0].trim()), Integer.parseInt(parts[1].trim())};
    }
}
