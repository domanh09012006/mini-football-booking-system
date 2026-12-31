package com.example.minifootballbookingsystem.common.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, RateLimitIntegrationTest.MutableClockConfig.class})
@TestPropertySource(properties = {
    "app.rate-limit.enabled=true",
    "app.rate-limit.login-per-ip-email-per-15-min=5",
    "app.rate-limit.login-per-ip-per-15-min=20",
    "app.rate-limit.register-per-ip-per-hour=2",
    "app.rate-limit.booking-per-ip-per-hour=2",
    "app.rate-limit.availability-per-ip-per-min=3",
    "app.rate-limit.booking-token-per-ip-per-min=3"
})
class RateLimitIntegrationTest {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Instant DEFAULT_NOW = Instant.parse("2026-12-30T02:00:00Z"); // 09:00 VN
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    static class MutableClock extends Clock {

        private final AtomicReference<Clock> delegate = new AtomicReference<>(
            Clock.fixed(DEFAULT_NOW, ZoneOffset.UTC)
        );

        void setFixed(Instant instant) {
            delegate.set(Clock.fixed(instant, ZoneOffset.UTC));
        }

        void advance(Duration duration) {
            delegate.updateAndGet(c -> Clock.fixed(c.instant().plus(duration), ZoneOffset.UTC));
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

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MutableClock testClock;

    @Autowired
    private RateLimiter rateLimiter;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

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

    private final List<Long> createdBookingIds = new ArrayList<>();
    private final List<Long> createdPriceRuleIds = new ArrayList<>();
    private final List<Long> createdOpeningHourIds = new ArrayList<>();
    private final List<Long> createdPitchIds = new ArrayList<>();
    private final List<Long> createdVenueIds = new ArrayList<>();
    private final List<Long> createdUserIds = new ArrayList<>();

    @BeforeEach
    void setUp() {
        testClock.setFixed(DEFAULT_NOW);
        rateLimiter.clear();
    }

    @AfterEach
    void tearDown() {
        testClock.setFixed(DEFAULT_NOW);
        rateLimiter.clear();
        if (!createdBookingIds.isEmpty()) {
            bookingRepository.deleteAllById(createdBookingIds);
            createdBookingIds.clear();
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

    private static String randomCancelToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private User createTestUser(String email, String rawPassword) {
        User u = new User(email, passwordEncoder.encode(rawPassword), Role.OWNER, "0901234567", DEFAULT_NOW);
        User saved = userRepository.saveAndFlush(u);
        createdUserIds.add(saved.getId());
        return saved;
    }

    private String createIsolatedVenueSlug() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        User owner = createTestUser("rl-venue-owner-" + suffix + "@example.com", "correct123");

        Venue venue = new Venue();
        venue.setOwner(owner);
        venue.setName("Cụm RL " + suffix);
        venue.setSlug("san-rl-" + suffix);
        venue.setAddress("10 Nguyễn Trãi");
        venue.setPhone("0901234567");
        venue.setTimezone("Asia/Ho_Chi_Minh");
        venue.setSlotStepMin(30);
        venue.setMinNoticeMin(60);
        venue.setMaxAdvanceDays(30);
        venue.setCancelBeforeHours(24);
        venue.setMaxPendingPerPhone(3);
        venue.setCreatedAt(testClock.instant());
        Venue savedVenue = venueRepository.saveAndFlush(venue);
        createdVenueIds.add(savedVenue.getId());

        for (int weekday = 1; weekday <= 7; weekday++) {
            OpeningHour oh = new OpeningHour();
            oh.setVenue(savedVenue);
            oh.setWeekday((short) weekday);
            oh.setOpenTime(TimeOfDay.parse("06:00"));
            oh.setCloseTime(TimeOfDay.parse("24:00"));
            createdOpeningHourIds.add(openingHourRepository.saveAndFlush(oh).getId());
        }

        PriceRule rule = new PriceRule();
        rule.setVenue(savedVenue);
        rule.setPitchType(PitchType.FIVE);
        rule.setWeekdays(List.of((short) 1, (short) 2, (short) 3, (short) 4, (short) 5, (short) 6, (short) 7));
        rule.setStartTime(TimeOfDay.parse("06:00"));
        rule.setEndTime(TimeOfDay.parse("24:00"));
        rule.setPricePerHour(300_000);
        rule.setLabel("Đồng giá");
        createdPriceRuleIds.add(priceRuleRepository.saveAndFlush(rule).getId());

        Pitch pitch = new Pitch();
        pitch.setVenue(savedVenue);
        pitch.setName("Sân 5A");
        pitch.setType(PitchType.FIVE);
        pitch.setActive(true);
        createdPitchIds.add(pitchRepository.saveAndFlush(pitch).getId());

        return savedVenue.getSlug();
    }

    @Test
    void login_pairLimit5Per15Min_blocksEvenCorrectPassword_resetsOnSuccess_andRespectsIpCap20() throws Exception {
        String existingEmail = "rl-user-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
        createTestUser(existingEmail, "correct123");
        String ip = "203.0.113.10";

        Logger appLogger = (Logger) LoggerFactory.getLogger("com.example.minifootballbookingsystem");
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        appLogger.addAppender(appender);
        try {
            // Sai 5 lần cùng (IP, email) -> đều 401
            for (int i = 0; i < 5; i++) {
                mockMvc.perform(post("/api/auth/login")
                        .header("X-Real-IP", ip)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"email":"%s","password":"wrongpassword"}
                            """.formatted(existingEmail.toUpperCase())))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.detail").value("Email hoặc mật khẩu không đúng"));
            }

            // Lần 6 gửi ĐÚNG mật khẩu vẫn bị chặn 429 có Retry-After (kiểm tra trước mật khẩu)
            MvcResult blocked = mockMvc.perform(post("/api/auth/login")
                    .header("X-Real-IP", ip)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {"email":"%s","password":"correct123"}
                        """.formatted(existingEmail)))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.retryAfterSeconds").isNumber())
                .andReturn();
            assertThat(Long.parseLong(blocked.getResponse().getHeader(HttpHeaders.RETRY_AFTER))).isPositive();

            // Cùng IP nhưng email khác vẫn được thử (chưa chạm ngưỡng 20/IP)
            String ghostEmail = "ghost-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
            MvcResult ghost401 = mockMvc.perform(post("/api/auth/login")
                    .header("X-Real-IP", ip)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {"email":"%s","password":"wrongpassword"}
                        """.formatted(ghostEmail)))
                .andExpect(status().isUnauthorized())
                .andReturn();
            assertThat(objectMapper.readTree(ghost401.getResponse().getContentAsString()).get("detail").asString())
                .isEqualTo("Email hoặc mật khẩu không đúng");

            // Email không tồn tại cũng bị 429 sau 5 lần sai (cùng hành vi)
            for (int i = 0; i < 4; i++) {
                mockMvc.perform(post("/api/auth/login")
                        .header("X-Real-IP", ip)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"email":"%s","password":"wrongpassword"}
                            """.formatted(ghostEmail)))
                    .andExpect(status().isUnauthorized());
            }
            mockMvc.perform(post("/api/auth/login")
                    .header("X-Real-IP", ip)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {"email":"%s","password":"wrongpassword"}
                        """.formatted(ghostEmail)))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER));

            // Đảm bảo email không bị ghi vào log
            String logs = appender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .reduce("", (a, b) -> a + "\n" + b);
            assertThat(logs).doesNotContain(existingEmail).doesNotContain(ghostEmail);
        } finally {
            appLogger.detachAppender(appender);
            appender.stop();
        }

        // Còn 10 lượt sai theo IP (đã dùng 10: 5 existing + 5 ghost). Thử thêm 2 lần sai rồi login đúng -> reset pair nhưng KHÔNG reset IP
        String secondEmail = "rl-user2-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
        createTestUser(secondEmail, "correct123");
        for (int i = 0; i < 4; i++) {
            mockMvc.perform(post("/api/auth/login")
                    .header("X-Real-IP", ip)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {"email":"%s","password":"wrongpassword"}
                        """.formatted(secondEmail)))
                .andExpect(status().isUnauthorized());
        }
        // Đăng nhập đúng -> reset cặp (ip, secondEmail), IP đã tiêu 14/20
        mockMvc.perform(post("/api/auth/login")
                .header("X-Real-IP", ip)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"%s","password":"correct123"}
                    """.formatted(secondEmail)))
            .andExpect(status().isOk());

        // Cặp đã reset nên được phép sai lại 5 lần trước khi IP chạm 20 (14 + 5 = 19)
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/auth/login")
                    .header("X-Real-IP", ip)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {"email":"%s","password":"wrongpassword"}
                        """.formatted(secondEmail)))
                .andExpect(status().isUnauthorized());
        }
        // Lần sai thứ 20 của IP với email thứ 3 -> 401 (đạt 20/20)
        mockMvc.perform(post("/api/auth/login")
                .header("X-Real-IP", ip)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"third-%s@example.com","password":"wrongpassword"}
                    """.formatted(UUID.randomUUID().toString().substring(0, 8))))
            .andExpect(status().isUnauthorized());

        // Lượt tiếp theo với BẤT KỲ email nào trên cùng IP -> 429 do chạm ngưỡng IP 20/15 phút
        mockMvc.perform(post("/api/auth/login")
                .header("X-Real-IP", ip)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"fourth@example.com","password":"wrongpassword"}
                    """))
            .andExpect(status().isTooManyRequests())
            .andExpect(header().exists(HttpHeaders.RETRY_AFTER));

        // Tiến Clock qua 15 phút -> dùng lại được bình thường
        testClock.advance(Duration.ofMinutes(16));
        mockMvc.perform(post("/api/auth/login")
                .header("X-Real-IP", ip)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"%s","password":"correct123"}
                    """.formatted(existingEmail)))
            .andExpect(status().isOk());
    }

    @Test
    void register_hitsLimit429_doesNotCreateUser_andSeparatesByRealIp() throws Exception {
        String ipA = "198.51.100.10";
        String ipB = "198.51.100.20";
        long countBefore = userRepository.count();

        for (int i = 0; i < 2; i++) {
            String email = "reg-rl-" + i + "-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
            MvcResult res = mockMvc.perform(post("/api/auth/register")
                    .header("X-Real-IP", ipA)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {"email":"%s","password":"password123","phone":"0901234567"}
                        """.formatted(email)))
                .andExpect(status().isCreated())
                .andReturn();
            createdUserIds.add(objectMapper.readTree(res.getResponse().getContentAsString())
                .get("user").get("id").asLong());
        }

        // Lần 3 từ ipA -> 429, không tạo user mới
        mockMvc.perform(post("/api/auth/register")
                .header("X-Real-IP", ipA)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"blocked-%s@example.com","password":"password123","phone":"0901234567"}
                    """.formatted(UUID.randomUUID().toString().substring(0, 8))))
            .andExpect(status().isTooManyRequests())
            .andExpect(header().exists(HttpHeaders.RETRY_AFTER));
        assertThat(userRepository.count()).isEqualTo(countBefore + 2);

        // ipB vẫn có hạn mức riêng
        String emailB = "reg-rl-b-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
        MvcResult resB = mockMvc.perform(post("/api/auth/register")
                .header("X-Real-IP", ipB)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"%s","password":"password123","phone":"0901234567"}
                    """.formatted(emailB)))
            .andExpect(status().isCreated())
            .andReturn();
        createdUserIds.add(objectMapper.readTree(resB.getResponse().getContentAsString())
            .get("user").get("id").asLong());
    }

    @Test
    void publicBooking_availability_andBookingTokenSharedCounter_return429WithoutMutatingDb() throws Exception {
        String slug = createIsolatedVenueSlug();
        LocalDate futureDate = LocalDate.ofInstant(testClock.instant(), VN_ZONE).plusDays(10);
        String targetDate = futureDate.toString();
        String ipAvail = "198.51.100.30";

        long pitchId = 0L;
        for (int i = 0; i < 3; i++) {
            MvcResult res = mockMvc.perform(get("/api/public/venues/{slug}/availability", slug)
                    .header("X-Real-IP", ipAvail)
                    .param("date", targetDate)
                    .param("durationMin", "60"))
                .andExpect(status().isOk())
                .andReturn();
            if (pitchId == 0L) {
                pitchId = objectMapper.readTree(res.getResponse().getContentAsString())
                    .get("pitches").get(0).get("pitchId").asLong();
            }
        }
        mockMvc.perform(get("/api/public/venues/{slug}/availability", slug)
                .header("X-Real-IP", ipAvail)
                .param("date", targetDate)
                .param("durationMin", "60"))
            .andExpect(status().isTooManyRequests())
            .andExpect(header().exists(HttpHeaders.RETRY_AFTER));

        // Public booking limit = 2/giờ/IP; request thứ 3 bị 429 và KHÔNG tạo thêm booking trong DB
        String ipBook = "198.51.100.40";
        long bookingsBefore = bookingRepository.count();
        for (int i = 0; i < 2; i++) {
            Instant startAt = futureDate.atTime(8 + i * 2, 0).atZone(VN_ZONE).toInstant();
            MvcResult res = mockMvc.perform(post("/api/public/venues/{slug}/bookings", slug)
                    .header("X-Real-IP", ipBook)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {
                          "pitchId": %d,
                          "startAt": "%s",
                          "durationMin": 60,
                          "customerName": "Khách RL %d",
                          "phone": "090988877%d"
                        }
                        """.formatted(pitchId, startAt, i, i)))
                .andExpect(status().isCreated())
                .andReturn();
            String token = objectMapper.readTree(res.getResponse().getContentAsString())
                .get("cancelToken").asString();
            createdBookingIds.add(bookingRepository.findByCancelToken(token).orElseThrow().getId());
        }
        Instant blockedStart = futureDate.atTime(14, 0).atZone(VN_ZONE).toInstant();
        mockMvc.perform(post("/api/public/venues/{slug}/bookings", slug)
                .header("X-Real-IP", ipBook)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "pitchId": %d,
                      "startAt": "%s",
                      "durationMin": 60,
                      "customerName": "Khách Bị Chặn",
                      "phone": "0909888779"
                    }
                    """.formatted(pitchId, blockedStart)))
            .andExpect(status().isTooManyRequests())
            .andExpect(header().exists(HttpHeaders.RETRY_AFTER));
        assertThat(bookingRepository.count()).isEqualTo(bookingsBefore + 2);

        // Booking token: GET và POST /cancel dùng chung 1 bộ đếm (limit = 3/phút/IP)
        Booking existing = bookingRepository.findById(createdBookingIds.getFirst()).orElseThrow();
        String cancelToken = existing.getCancelToken();
        String ipToken = "198.51.100.50";

        Logger appLogger = (Logger) LoggerFactory.getLogger("com.example.minifootballbookingsystem");
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        appLogger.addAppender(appender);
        try {
            for (int i = 0; i < 3; i++) {
                mockMvc.perform(get("/api/public/bookings/{token}", cancelToken)
                        .header("X-Real-IP", ipToken))
                    .andExpect(status().isOk());
            }
            // Request thứ 4 là POST /cancel -> bị chặn 429 và booking vẫn giữ CONFIRMED
            mockMvc.perform(post("/api/public/bookings/{token}/cancel", cancelToken)
                    .header("X-Real-IP", ipToken))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER));

            Booking after = bookingRepository.findById(existing.getId()).orElseThrow();
            assertThat(after.getStatus()).isEqualTo(BookingStatus.CONFIRMED);

            String logs = appender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .reduce("", (a, b) -> a + "\n" + b);
            assertThat(logs).doesNotContain(cancelToken);
        } finally {
            appLogger.detachAppender(appender);
            appender.stop();
        }
    }
}
