package com.example.minifootballbookingsystem.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Integration tests verifying PostgreSQL {@code lock_timeout} (SQLState {@code 55P03})
 * maps to HTTP 503 with {@code Retry-After} without hanging or masking other errors.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@TestPropertySource(properties = "app.booking.lock-timeout=300ms")
class LockTimeoutIntegrationTest {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private DataSource dataSource;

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

    @AfterEach
    void tearDown() {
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

    private record Fixture(String token, Venue venue, Pitch pitch) {
    }

    private Fixture createFixture() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        MvcResult reg = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"lock-%s@example.com","password":"password123","phone":"0901234567"}
                    """.formatted(suffix)))
            .andExpect(status().isCreated())
            .andReturn();
        JsonNode regJson = objectMapper.readTree(reg.getResponse().getContentAsString());
        String token = regJson.get("accessToken").asString();
        createdUserIds.add(regJson.get("user").get("id").asLong());

        String slug = "san-lock-" + suffix;
        MvcResult vRes = mockMvc.perform(post("/api/owner/venues")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Cụm Lock %s","slug":"%s","address":"10 Nguyễn Trãi","phone":"0901234567"}
                    """.formatted(suffix, slug)))
            .andExpect(status().isCreated())
            .andReturn();
        long venueId = objectMapper.readTree(vRes.getResponse().getContentAsString()).get("id").asLong();
        createdVenueIds.add(venueId);
        Venue venue = venueRepository.findById(venueId).orElseThrow();

        for (int weekday = 1; weekday <= 7; weekday++) {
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
        rule.setWeekdays(List.of((short) 1, (short) 2, (short) 3, (short) 4, (short) 5, (short) 6, (short) 7));
        rule.setStartTime(TimeOfDay.parse("06:00"));
        rule.setEndTime(TimeOfDay.parse("24:00"));
        rule.setPricePerHour(400_000);
        rule.setLabel("Đồng giá");
        createdPriceRuleIds.add(priceRuleRepository.save(rule).getId());

        Pitch pitch = new Pitch();
        pitch.setVenue(venue);
        pitch.setName("Sân 5 Lock");
        pitch.setType(PitchType.FIVE);
        pitch.setActive(true);
        pitch = pitchRepository.save(pitch);
        createdPitchIds.add(pitch.getId());

        return new Fixture(token, venue, pitch);
    }

    private static String randomCancelToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    @Test
    void publicBooking_returns503WhenPitchLockHeldPastTimeout_andSucceedsAfterRelease() throws Exception {
        Fixture fixture = createFixture();
        LocalDate futureDate = LocalDate.now(VN_ZONE).plusDays(2);
        Instant startAt = futureDate.atTime(18, 0).atZone(VN_ZONE).toInstant();
        String bookingPayload = """
            {
              "pitchId": %d,
              "startAt": "%s",
              "durationMin": 60,
              "customerName": "Khách Chờ Khóa",
              "phone": "0901234567"
            }
            """.formatted(fixture.pitch().getId(), startAt);

        CountDownLatch lockAcquired = new CountDownLatch(1);
        CountDownLatch releaseLock = new CountDownLatch(1);

        ExecutorService executor = Executors.newSingleThreadExecutor();
        Future<?> lockHolder = executor.submit(() -> {
            try (Connection conn = dataSource.getConnection()) {
                conn.setAutoCommit(false);
                try (PreparedStatement ps = conn.prepareStatement("SELECT id FROM pitches WHERE id = ? FOR UPDATE")) {
                    ps.setLong(1, fixture.pitch().getId());
                    try (ResultSet rs = ps.executeQuery()) {
                        assertThat(rs.next()).isTrue();
                    }
                }
                lockAcquired.countDown();
                releaseLock.await(10, TimeUnit.SECONDS);
                conn.commit();
            }
            return null;
        });

        try {
            assertThat(lockAcquired.await(5, TimeUnit.SECONDS)).isTrue();

            long startedNanos = System.nanoTime();
            mockMvc.perform(post("/api/public/venues/{slug}/bookings", fixture.venue().getSlug())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(bookingPayload))
                .andExpect(status().isServiceUnavailable())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.detail").value("Hệ thống đang bận, vui lòng thử lại"));
            long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedNanos);
            assertThat(elapsedMs).as("Phải trả 503 nhanh gần 300ms, không treo").isLessThan(3000L);
        } finally {
            releaseLock.countDown();
            lockHolder.get(5, TimeUnit.SECONDS);
            executor.shutdownNow();
        }

        // Sau khi nhả khóa hàng sân -> đặt lại cùng khung giờ thành công 201
        mockMvc.perform(post("/api/public/venues/{slug}/bookings", fixture.venue().getSlug())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingPayload))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    void ownerStatusUpdate_returns503WhenBookingLockHeldPastTimeout() throws Exception {
        Fixture fixture = createFixture();
        Instant startAt = Instant.now().plusSeconds(7200);
        Booking booking = new Booking();
        booking.setVenue(fixture.venue());
        booking.setPitch(fixture.pitch());
        booking.setCustomerName("Khách Khóa Trạng Thái");
        booking.setPhone("0902345678");
        booking.setStartAt(startAt);
        booking.setEndAt(startAt.plusSeconds(3600));
        booking.setPrice(400_000);
        booking.setStatus(BookingStatus.CONFIRMED);
        booking.setSource(BookingSource.ONLINE);
        booking.setCancelToken(randomCancelToken());
        booking.setSeenByOwner(false);
        booking.setCreatedAt(Instant.now());
        booking = bookingRepository.saveAndFlush(booking);
        final long bookingId = booking.getId();

        CountDownLatch lockAcquired = new CountDownLatch(1);
        CountDownLatch releaseLock = new CountDownLatch(1);
        ExecutorService executor = Executors.newSingleThreadExecutor();
        Future<?> lockHolder = executor.submit(() -> {
            try (Connection conn = dataSource.getConnection()) {
                conn.setAutoCommit(false);
                try (PreparedStatement ps = conn.prepareStatement("SELECT id FROM bookings WHERE id = ? FOR UPDATE")) {
                    ps.setLong(1, bookingId);
                    try (ResultSet rs = ps.executeQuery()) {
                        assertThat(rs.next()).isTrue();
                    }
                }
                lockAcquired.countDown();
                releaseLock.await(10, TimeUnit.SECONDS);
                conn.commit();
            }
            return null;
        });

        try {
            assertThat(lockAcquired.await(5, TimeUnit.SECONDS)).isTrue();

            mockMvc.perform(patch("/api/owner/bookings/{id}/status", bookingId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + fixture.token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"status\":\"CANCELLED\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.detail").value("Hệ thống đang bận, vui lòng thử lại"));
        } finally {
            releaseLock.countDown();
            lockHolder.get(5, TimeUnit.SECONDS);
            executor.shutdownNow();
        }
    }
}
