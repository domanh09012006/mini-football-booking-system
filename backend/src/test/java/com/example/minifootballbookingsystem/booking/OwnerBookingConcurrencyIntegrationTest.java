package com.example.minifootballbookingsystem.booking;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.minifootballbookingsystem.TestcontainersConfiguration;
import com.example.minifootballbookingsystem.auth.repository.UserRepository;
import com.example.minifootballbookingsystem.booking.entity.Booking;
import com.example.minifootballbookingsystem.booking.entity.BookingSource;
import com.example.minifootballbookingsystem.booking.entity.BookingStatus;
import com.example.minifootballbookingsystem.booking.repository.BookingRepository;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Concurrency integration tests for owner manual bookings (T19) and owner status updates racing
 * against customer self-cancellation (T18 vs T16).
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "spring.datasource.hikari.maximum-pool-size=20"
)
@Import({TestcontainersConfiguration.class, OwnerBookingConcurrencyIntegrationTest.MutableClockConfig.class})
class OwnerBookingConcurrencyIntegrationTest {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    /** 2026-12-28 09:00 giờ Việt Nam (Thứ Hai). */
    private static final Instant DEFAULT_NOW = Instant.parse("2026-12-28T02:00:00Z");
    private static final LocalDate BASE_DATE = LocalDate.of(2026, 12, 29);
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

    private record OwnerVenueFixture(String token, Venue venue) {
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

    private static String uniquePhone(int round, int index) {
        return String.format("09%08d", round * 100 + index + 1);
    }

    private String baseUrl(String path) {
        return "http://localhost:" + port + path;
    }

    private OwnerVenueFixture createConfiguredOwnerAndVenue() throws Exception {
        String suffix = uniqueSuffix();
        String regBody = """
            {"email":"oconc-%s@example.com","password":"password123","phone":"0901234567"}
            """.formatted(suffix);
        HttpResponse<String> regRes = httpClient.send(
            HttpRequest.newBuilder()
                .uri(URI.create(baseUrl("/api/auth/register")))
                .header("Content-Type", "application/json; charset=utf-8")
                .POST(HttpRequest.BodyPublishers.ofString(regBody, StandardCharsets.UTF_8))
                .build(),
            HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
        );
        assertThat(regRes.statusCode()).isEqualTo(201);
        JsonNode regJson = objectMapper.readTree(regRes.body());
        String token = regJson.get("accessToken").asString();
        createdUserIds.add(regJson.get("user").get("id").asLong());

        String slug = "san-oconc-" + suffix;
        String venueBody = """
            {"name":"Cụm Đua Chủ Sân","slug":"%s","address":"789 Đường Test","phone":"0901234567","cancelBeforeHours":24}
            """.formatted(slug);
        HttpResponse<String> venueRes = httpClient.send(
            HttpRequest.newBuilder()
                .uri(URI.create(baseUrl("/api/owner/venues")))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json; charset=utf-8")
                .POST(HttpRequest.BodyPublishers.ofString(venueBody, StandardCharsets.UTF_8))
                .build(),
            HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
        );
        assertThat(venueRes.statusCode()).isEqualTo(201);
        long venueId = objectMapper.readTree(venueRes.body()).get("id").asLong();
        createdVenueIds.add(venueId);
        Venue venue = venueRepository.findById(venueId).orElseThrow();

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

        return new OwnerVenueFixture(token, venue);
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

    private HttpResponse<String> postManualBooking(
        String token,
        long venueId,
        long pitchId,
        Instant startAt,
        String name,
        String phone
    ) throws Exception {
        String body = """
            {
              "pitchId": %d,
              "startAt": "%s",
              "durationMin": 90,
              "customerName": "%s",
              "phone": "%s"
            }
            """.formatted(pitchId, startAt.toString(), name, phone);
        return httpClient.send(
            HttpRequest.newBuilder()
                .uri(URI.create(baseUrl("/api/owner/venues/" + venueId + "/bookings")))
                .timeout(Duration.ofSeconds(15))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json; charset=utf-8")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build(),
            HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
        );
    }

    private HttpResponse<String> postPublicBooking(
        String slug,
        long pitchId,
        Instant startAt,
        String name,
        String phone
    ) throws Exception {
        String body = """
            {
              "pitchId": %d,
              "startAt": "%s",
              "durationMin": 90,
              "customerName": "%s",
              "phone": "%s"
            }
            """.formatted(pitchId, startAt.toString(), name, phone);
        return httpClient.send(
            HttpRequest.newBuilder()
                .uri(URI.create(baseUrl("/api/public/venues/" + slug + "/bookings")))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json; charset=utf-8")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build(),
            HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
        );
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
            assertThat(readyLatch.await(10, TimeUnit.SECONDS)).isTrue();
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
    void manualBooking_12ConcurrentSamePitchSameSlot_exactlyOne201AndEleven409_repeated3Times() throws Exception {
        OwnerVenueFixture owner = createConfiguredOwnerAndVenue();
        Pitch pitch = createPitch(owner.venue(), "Sân 5A");

        for (int round = 0; round < 3; round++) {
            LocalDate date = BASE_DATE.plusDays(round);
            Instant startAt = vnTime(date, 18, 0);
            int currentRound = round;

            List<Callable<HttpResponse<String>>> tasks = new ArrayList<>();
            for (int i = 0; i < 12; i++) {
                int idx = i;
                tasks.add(() -> postManualBooking(
                    owner.token(),
                    owner.venue().getId(),
                    pitch.getId(),
                    startAt,
                    "Khách Thủ Công " + currentRound + "-" + idx,
                    uniquePhone(currentRound, idx)
                ));
            }

            List<HttpResponse<String>> responses = runConcurrently(tasks);
            long createdCount = responses.stream().filter(r -> r.statusCode() == 201).count();
            long conflictCount = responses.stream().filter(r -> r.statusCode() == 409).count();
            long error5xxCount = responses.stream().filter(r -> r.statusCode() >= 500).count();

            assertThat(error5xxCount).as("Vòng %d không được có 5xx", round).isZero();
            assertThat(createdCount).as("Vòng %d phải có đúng 1 lượt 201", round).isEqualTo(1);
            assertThat(conflictCount).as("Vòng %d phải có đúng 11 lượt 409", round).isEqualTo(11);
        }
    }

    @Test
    void mixed6PublicAnd6Manual_samePitchSameSlot_exactlyOne201AndEleven409_repeated3Times() throws Exception {
        OwnerVenueFixture owner = createConfiguredOwnerAndVenue();
        Pitch pitch = createPitch(owner.venue(), "Sân 5A");

        for (int round = 0; round < 3; round++) {
            LocalDate date = BASE_DATE.plusDays(round);
            Instant startAt = vnTime(date, 19, 30);
            int currentRound = round;

            List<Callable<HttpResponse<String>>> tasks = new ArrayList<>();
            for (int i = 0; i < 6; i++) {
                int idx = i;
                tasks.add(() -> postPublicBooking(
                    owner.venue().getSlug(),
                    pitch.getId(),
                    startAt,
                    "Khách Online " + currentRound + "-" + idx,
                    uniquePhone(currentRound, idx)
                ));
            }
            for (int i = 6; i < 12; i++) {
                int idx = i;
                tasks.add(() -> postManualBooking(
                    owner.token(),
                    owner.venue().getId(),
                    pitch.getId(),
                    startAt,
                    "Khách Phone " + currentRound + "-" + idx,
                    uniquePhone(currentRound, idx)
                ));
            }

            List<HttpResponse<String>> responses = runConcurrently(tasks);
            long createdCount = responses.stream().filter(r -> r.statusCode() == 201).count();
            long conflictCount = responses.stream().filter(r -> r.statusCode() == 409).count();
            long error5xxCount = responses.stream().filter(r -> r.statusCode() >= 500).count();

            assertThat(error5xxCount).as("Vòng %d không được có 5xx/deadlock", round).isZero();
            assertThat(createdCount).as("Vòng %d phải có đúng 1 lượt 201", round).isEqualTo(1);
            assertThat(conflictCount).as("Vòng %d phải có đúng 11 lượt 409", round).isEqualTo(11);
        }
    }

    @Test
    void customerCancelAndOwnerStatusChange_concurrent_consistentStateAndNo500_repeated5Times() throws Exception {
        OwnerVenueFixture owner = createConfiguredOwnerAndVenue();
        owner.venue().setCancelBeforeHours(0);
        venueRepository.saveAndFlush(owner.venue());

        // Dùng 5 sân khác nhau để giữ Clock cố định ở DEFAULT_NOW (JWT luôn còn hạn),
        // đồng thời đặt startAt == DEFAULT_NOW để cả khách hủy (cancelBeforeHours=0) lẫn chủ đổi COMPLETED đều hợp lệ.
        Instant startAt = DEFAULT_NOW;
        Instant endAt = startAt.plus(Duration.ofMinutes(90));

        for (int round = 0; round < 5; round++) {
            Pitch pitch = createPitch(owner.venue(), "Sân Đua " + round);

            Booking booking = new Booking();
            booking.setVenue(owner.venue());
            booking.setPitch(pitch);
            booking.setCustomerName("Khách Đua Trạng Thái " + round);
            booking.setPhone(uniquePhone(round, 50));
            booking.setStartAt(startAt);
            booking.setEndAt(endAt);
            booking.setPrice(450_000);
            booking.setStatus(BookingStatus.CONFIRMED);
            booking.setSource(BookingSource.ONLINE);
            booking.setCancelToken(randomCancelToken());
            booking.setSeenByOwner(true);
            booking.setCreatedAt(startAt.minus(Duration.ofDays(1)));
            booking = bookingRepository.saveAndFlush(booking);

            long bookingId = booking.getId();
            String cancelToken = booking.getCancelToken();

            List<Callable<HttpResponse<String>>> tasks = List.of(
                () -> httpClient.send(
                    HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl("/api/public/bookings/" + cancelToken + "/cancel")))
                        .timeout(Duration.ofSeconds(15))
                        .POST(HttpRequest.BodyPublishers.ofString("", StandardCharsets.UTF_8))
                        .build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
                ),
                () -> httpClient.send(
                    HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl("/api/owner/bookings/" + bookingId + "/status")))
                        .timeout(Duration.ofSeconds(15))
                        .header("Authorization", "Bearer " + owner.token())
                        .header("Content-Type", "application/json; charset=utf-8")
                        .method("PATCH", HttpRequest.BodyPublishers.ofString(
                            "{\"status\":\"COMPLETED\"}", StandardCharsets.UTF_8
                        ))
                        .build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
                )
            );

            List<HttpResponse<String>> responses = runConcurrently(tasks);
            int customerStatus = responses.get(0).statusCode();
            int ownerStatus = responses.get(1).statusCode();

            assertThat(customerStatus).isIn(200, 409);
            assertThat(ownerStatus).isIn(200, 409);
            assertThat(customerStatus == 200 ^ ownerStatus == 200)
                .as("Vòng %d: đúng 1 trong 2 thao tác thắng (customer=%d, owner=%d)", round, customerStatus, ownerStatus)
                .isTrue();

            Booking after = bookingRepository.findById(bookingId).orElseThrow();
            if (customerStatus == 200) {
                assertThat(after.getStatus()).isEqualTo(BookingStatus.CANCELLED);
                assertThat(after.getSeenByOwner()).isFalse();
            } else {
                assertThat(after.getStatus()).isEqualTo(BookingStatus.COMPLETED);
            }
        }
    }
}
