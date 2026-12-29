package com.example.minifootballbookingsystem.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.example.minifootballbookingsystem.TestcontainersConfiguration;
import com.example.minifootballbookingsystem.auth.repository.UserRepository;
import com.example.minifootballbookingsystem.booking.entity.Booking;
import com.example.minifootballbookingsystem.booking.entity.BookingSource;
import com.example.minifootballbookingsystem.booking.entity.BookingStatus;
import com.example.minifootballbookingsystem.booking.repository.BookingRepository;
import com.example.minifootballbookingsystem.booking.service.BookingService;
import com.example.minifootballbookingsystem.common.time.TimeOfDay;
import com.example.minifootballbookingsystem.pitch.entity.Closure;
import com.example.minifootballbookingsystem.pitch.entity.OpeningHour;
import com.example.minifootballbookingsystem.pitch.entity.Pitch;
import com.example.minifootballbookingsystem.pitch.entity.PitchType;
import com.example.minifootballbookingsystem.pitch.repository.ClosureRepository;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Integration tests for owner booking management (T18) and manual booking creation (T19).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, OwnerBookingIntegrationTest.MutableClockConfig.class})
class OwnerBookingIntegrationTest {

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

    private record OwnerVenueFixture(String token, long userId, Venue venue) {
    }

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
    private ClosureRepository closureRepository;

    @Autowired
    private PriceRuleRepository priceRuleRepository;

    @Autowired
    private BookingRepository bookingRepository;

    private final List<Long> createdClosureIds = new ArrayList<>();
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
        if (!createdClosureIds.isEmpty()) {
            closureRepository.deleteAllById(createdClosureIds);
            createdClosureIds.clear();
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

    private OwnerVenueFixture createOwnerAndVenue(int slotStepMin, List<Integer> openWeekdays, boolean withPriceRule)
        throws Exception {
        String suffix = uniqueSuffix();
        MvcResult reg = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"own-%s@example.com","password":"password123","phone":"0901 234 567"}
                    """.formatted(suffix)))
            .andExpect(status().isCreated())
            .andReturn();
        JsonNode regJson = objectMapper.readTree(reg.getResponse().getContentAsString());
        String token = regJson.get("accessToken").asString();
        long userId = regJson.get("user").get("id").asLong();
        createdUserIds.add(userId);

        String slug = "san-own-" + suffix;
        MvcResult vRes = mockMvc.perform(post("/api/owner/venues")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "name":"Cụm %s",
                      "slug":"%s",
                      "address":"100 Đường Lê Lợi, Q1",
                      "phone":"0901234567",
                      "slotStepMin":%d,
                      "minNoticeMin":60,
                      "maxAdvanceDays":30,
                      "cancelBeforeHours":24,
                      "maxPendingPerPhone":2
                    }
                    """.formatted(slug, slug, slotStepMin)))
            .andExpect(status().isCreated())
            .andReturn();
        long venueId = objectMapper.readTree(vRes.getResponse().getContentAsString()).get("id").asLong();
        createdVenueIds.add(venueId);
        Venue venue = venueRepository.findById(venueId).orElseThrow();

        for (int weekday : openWeekdays) {
            OpeningHour oh = new OpeningHour();
            oh.setVenue(venue);
            oh.setWeekday((short) weekday);
            oh.setOpenTime(TimeOfDay.parse("06:00"));
            oh.setCloseTime(TimeOfDay.parse("24:00"));
            createdOpeningHourIds.add(openingHourRepository.save(oh).getId());
        }

        if (withPriceRule && !openWeekdays.isEmpty()) {
            PriceRule rule = new PriceRule();
            rule.setVenue(venue);
            rule.setPitchType(PitchType.FIVE);
            rule.setWeekdays(openWeekdays.stream().map(Integer::shortValue).toList());
            rule.setStartTime(TimeOfDay.parse("06:00"));
            rule.setEndTime(TimeOfDay.parse("24:00"));
            rule.setPricePerHour(400_000);
            rule.setLabel("Đồng giá");
            createdPriceRuleIds.add(priceRuleRepository.save(rule).getId());
        }

        return new OwnerVenueFixture(token, userId, venue);
    }

    private Pitch createPitch(Venue venue, String name, PitchType type, boolean active) {
        Pitch pitch = new Pitch();
        pitch.setVenue(venue);
        pitch.setName(name);
        pitch.setType(type);
        pitch.setActive(active);
        Pitch saved = pitchRepository.save(pitch);
        createdPitchIds.add(saved.getId());
        return saved;
    }

    private Booking insertBooking(
        Venue venue,
        Pitch pitch,
        Instant startAt,
        Instant endAt,
        int price,
        BookingStatus status,
        BookingSource source,
        boolean seenByOwner,
        Instant createdAt
    ) {
        Booking booking = new Booking();
        booking.setVenue(venue);
        booking.setPitch(pitch);
        booking.setCustomerName("Nguyễn Văn A");
        booking.setPhone("0902333444");
        booking.setTeamName("FC Demo");
        booking.setStartAt(startAt);
        booking.setEndAt(endAt);
        booking.setPrice(price);
        booking.setStatus(status);
        booking.setSource(source);
        booking.setCancelToken(randomCancelToken());
        booking.setSeenByOwner(seenByOwner);
        booking.setCreatedAt(createdAt);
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
    void listBookingsByDate_returnsAllFields_showsOvernightOnStartDateOnly_andIsolatesVenue() throws Exception {
        OwnerVenueFixture ownerA = createOwnerAndVenue(30, List.of(1, 2, 3), true);
        OwnerVenueFixture ownerB = createOwnerAndVenue(30, List.of(1, 2, 3), true);
        Pitch pitchA = createPitch(ownerA.venue(), "Sân 5A", PitchType.FIVE, true);
        Pitch pitchB = createPitch(ownerB.venue(), "Sân 5B", PitchType.FIVE, true);

        LocalDate monday = LocalDate.of(2026, 12, 28);
        LocalDate tuesday = LocalDate.of(2026, 12, 29);

        // Booking kết thúc đúng 24:00 (hiển thị endTime = "24:00")
        Booking endOfDay = insertBooking(
            ownerA.venue(), pitchA,
            vnTime(monday, 22, 30), tuesday.atStartOfDay(VN_ZONE).toInstant(),
            600_000, BookingStatus.CONFIRMED, BookingSource.ONLINE, false, DEFAULT_NOW
        );
        // Booking vắt qua nửa đêm 23:30 ngày Thứ Hai -> 01:00 ngày Thứ Ba (chỉ hiện ở Thứ Hai!)
        Pitch pitchA2 = createPitch(ownerA.venue(), "Sân 5A2", PitchType.FIVE, true);
        Booking overnight = insertBooking(
            ownerA.venue(), pitchA2,
            vnTime(monday, 23, 30), vnTime(tuesday, 1, 0),
            600_000, BookingStatus.CONFIRMED, BookingSource.PHONE, true, DEFAULT_NOW
        );
        // Booking thuộc cụm B cùng ngày -> không lẫn vào cụm A
        insertBooking(
            ownerB.venue(), pitchB,
            vnTime(monday, 18, 0), vnTime(monday, 19, 30),
            600_000, BookingStatus.CONFIRMED, BookingSource.ONLINE, false, DEFAULT_NOW
        );

        mockMvc.perform(get("/api/owner/venues/{id}/bookings", ownerA.venue().getId())
                .param("date", monday.toString())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].id").value(endOfDay.getId()))
            .andExpect(jsonPath("$[0].venueId").value(ownerA.venue().getId()))
            .andExpect(jsonPath("$[0].pitchId").value(pitchA.getId()))
            .andExpect(jsonPath("$[0].pitchName").value("Sân 5A"))
            .andExpect(jsonPath("$[0].pitchType").value("FIVE"))
            .andExpect(jsonPath("$[0].customerName").value("Nguyễn Văn A"))
            .andExpect(jsonPath("$[0].phone").value("0902333444"))
            .andExpect(jsonPath("$[0].teamName").value("FC Demo"))
            .andExpect(jsonPath("$[0].startTime").value("22:30"))
            .andExpect(jsonPath("$[0].endTime").value("24:00"))
            .andExpect(jsonPath("$[0].price").value(600_000))
            .andExpect(jsonPath("$[0].status").value("CONFIRMED"))
            .andExpect(jsonPath("$[0].source").value("ONLINE"))
            .andExpect(jsonPath("$[0].seen").value(false))
            .andExpect(jsonPath("$[0].seenByOwner").value(false))
            .andExpect(jsonPath("$[0].createdAt").isNotEmpty())
            .andExpect(jsonPath("$[1].id").value(overnight.getId()))
            .andExpect(jsonPath("$[1].startTime").value("23:30"))
            .andExpect(jsonPath("$[1].endTime").value("01:00"))
            .andExpect(jsonPath("$[1].seen").value(true));

        // Ngày Thứ Ba không được hiện booking vắt qua nửa đêm bắt đầu từ Thứ Hai
        mockMvc.perform(get("/api/owner/venues/{id}/bookings", ownerA.venue().getId())
                .param("date", tuesday.toString())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void updateStatus_validTransitions_idempotent_andCancelRestoresPublicAvailability() throws Exception {
        OwnerVenueFixture owner = createOwnerAndVenue(30, List.of(1, 2), true);
        Pitch pitch = createPitch(owner.venue(), "Sân 5A", PitchType.FIVE, true);
        LocalDate monday = LocalDate.of(2026, 12, 28);   // DEFAULT_NOW = 09:00 giờ VN
        LocalDate tuesday = LocalDate.of(2026, 12, 29);

        // Booking đã bắt đầu (08:00-09:30 khi Clock là 09:00) -> đủ điều kiện chuyển COMPLETED / NO_SHOW
        Booking booking = insertBooking(
            owner.venue(), pitch,
            vnTime(monday, 8, 0), vnTime(monday, 9, 30),
            600_000, BookingStatus.CONFIRMED, BookingSource.ONLINE, false, DEFAULT_NOW
        );

        // CONFIRMED -> COMPLETED -> NO_SHOW -> CONFIRMED -> CONFIRMED (idempotent)
        mockMvc.perform(patch("/api/owner/bookings/{id}/status", booking.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"COMPLETED\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("COMPLETED"))
            .andExpect(jsonPath("$.startTime").value("08:00"))
            .andExpect(jsonPath("$.endTime").value("09:30"))
            .andExpect(jsonPath("$.seen").value(false));

        mockMvc.perform(patch("/api/owner/bookings/{id}/status", booking.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"NO_SHOW\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("NO_SHOW"));

        mockMvc.perform(patch("/api/owner/bookings/{id}/status", booking.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"CONFIRMED\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("CONFIRMED"));

        // Idempotent về chính trạng thái hiện tại
        mockMvc.perform(patch("/api/owner/bookings/{id}/status", booking.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"CONFIRMED\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("CONFIRMED"));

        // Chủ sân hủy khi chưa đến giờ cũng được phép, đồng thời giữ nguyên seen_by_owner = true
        Booking seenBooking = insertBooking(
            owner.venue(), pitch,
            vnTime(tuesday, 20, 0), vnTime(tuesday, 21, 30),
            600_000, BookingStatus.CONFIRMED, BookingSource.PHONE, true, DEFAULT_NOW
        );

        MvcResult beforeAvail = mockMvc.perform(get("/api/public/venues/{slug}/availability", owner.venue().getSlug())
                .param("date", tuesday.toString())
                .param("durationMin", "90"))
            .andExpect(status().isOk())
            .andReturn();
        assertThat(startTimes(objectMapper.readTree(beforeAvail.getResponse().getContentAsString())
            .get("pitches").get(0))).doesNotContain("20:00");

        mockMvc.perform(patch("/api/owner/bookings/{id}/status", seenBooking.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"CANCELLED\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("CANCELLED"))
            .andExpect(jsonPath("$.seen").value(true));

        // Slot 20:00 được trả lại trên availability công khai
        MvcResult afterAvail = mockMvc.perform(get("/api/public/venues/{slug}/availability", owner.venue().getSlug())
                .param("date", tuesday.toString())
                .param("durationMin", "90"))
            .andExpect(status().isOk())
            .andReturn();
        assertThat(startTimes(objectMapper.readTree(afterAvail.getResponse().getContentAsString())
            .get("pitches").get(0))).contains("20:00");
    }

    @Test
    void updateStatus_rejectsBeforeStart_fromCancelled_fromCompletedToCancelled_invalidBody_andEnforcesAuthOwnership()
        throws Exception {
        OwnerVenueFixture ownerA = createOwnerAndVenue(30, List.of(1, 2), true);
        OwnerVenueFixture ownerB = createOwnerAndVenue(30, List.of(1, 2), true);
        Pitch pitchA = createPitch(ownerA.venue(), "Sân 5A", PitchType.FIVE, true);
        LocalDate tuesday = LocalDate.of(2026, 12, 29);

        Booking future = insertBooking(
            ownerA.venue(), pitchA,
            vnTime(tuesday, 18, 0), vnTime(tuesday, 19, 30),
            600_000, BookingStatus.CONFIRMED, BookingSource.ONLINE, false, DEFAULT_NOW
        );
        Booking cancelled = insertBooking(
            ownerA.venue(), pitchA,
            vnTime(tuesday, 12, 0), vnTime(tuesday, 13, 0),
            400_000, BookingStatus.CANCELLED, BookingSource.ONLINE, true, DEFAULT_NOW
        );
        Booking completed = insertBooking(
            ownerA.venue(), pitchA,
            vnTime(tuesday, 10, 0), vnTime(tuesday, 11, 0),
            400_000, BookingStatus.COMPLETED, BookingSource.ONLINE, true, DEFAULT_NOW
        );

        // COMPLETED/NO_SHOW trước giờ đá -> 409 "Chưa đến giờ đá"
        for (String target : List.of("COMPLETED", "NO_SHOW")) {
            mockMvc.perform(patch("/api/owner/bookings/{id}/status", future.getId())
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"status\":\"" + target + "\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(BookingService.BEFORE_START_TIME_MESSAGE));
        }

        // Từ CANCELLED sang bất kỳ trạng thái khác -> 409
        mockMvc.perform(patch("/api/owner/bookings/{id}/status", cancelled.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"CONFIRMED\"}"))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.detail").value(BookingService.ALREADY_CANCELLED_TRANSITION_MESSAGE));

        // COMPLETED -> CANCELLED không cho phép -> 409
        mockMvc.perform(patch("/api/owner/bookings/{id}/status", completed.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"CANCELLED\"}"))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.detail").value(BookingService.INVALID_STATUS_TRANSITION_MESSAGE));

        // Status sai enum hoặc thiếu -> 400
        mockMvc.perform(patch("/api/owner/bookings/{id}/status", future.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"UNKNOWN\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.status").isNotEmpty());

        mockMvc.perform(patch("/api/owner/bookings/{id}/status", future.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.status").isNotEmpty());

        // Chủ B đổi booking của chủ A -> 403
        mockMvc.perform(patch("/api/owner/bookings/{id}/status", future.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerB.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"CANCELLED\"}"))
            .andExpect(status().isForbidden());

        // Không tồn tại -> 404
        mockMvc.perform(patch("/api/owner/bookings/{id}/status", 999_999_999L)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"CANCELLED\"}"))
            .andExpect(status().isNotFound());

        // Không token -> 401
        mockMvc.perform(patch("/api/owner/bookings/{id}/status", future.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"CANCELLED\"}"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void seenAndUnseenCount_tracksPublicBooking_seen_customerCancel_excludesEnded_runsExplain_andEnforcesOwnership()
        throws Exception {
        OwnerVenueFixture ownerA = createOwnerAndVenue(30, List.of(1, 2), true);
        OwnerVenueFixture ownerB = createOwnerAndVenue(30, List.of(1, 2), true);
        Pitch pitchA = createPitch(ownerA.venue(), "Sân 5A", PitchType.FIVE, true);
        Pitch pitchB = createPitch(ownerB.venue(), "Sân 5B", PitchType.FIVE, true);
        LocalDate tuesday = LocalDate.of(2026, 12, 29);

        // Booking đã kết thúc trong quá khứ (seen = false) -> KHÔNG được tính vào unseen-count
        insertBooking(
            ownerA.venue(), pitchA,
            vnTime(LocalDate.of(2026, 12, 28), 6, 0), vnTime(LocalDate.of(2026, 12, 28), 7, 0),
            400_000, BookingStatus.CONFIRMED, BookingSource.ONLINE, false, DEFAULT_NOW.minus(Duration.ofHours(3))
        );
        // Booking cụm B chưa xem -> KHÔNG lẫn vào cụm A
        insertBooking(
            ownerB.venue(), pitchB,
            vnTime(tuesday, 18, 0), vnTime(tuesday, 19, 30),
            600_000, BookingStatus.CONFIRMED, BookingSource.ONLINE, false, DEFAULT_NOW
        );

        // Ban đầu cụm A có count = 0, since = null
        mockMvc.perform(get("/api/owner/venues/{id}/bookings/unseen-count", ownerA.venue().getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.count").value(0))
            .andExpect(jsonPath("$.since").isEmpty());

        // Khách đặt online -> unseen-count tăng lên 1
        MvcResult bookRes = mockMvc.perform(post("/api/public/venues/{slug}/bookings", ownerA.venue().getSlug())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "pitchId": %d,
                      "startAt": "%s",
                      "durationMin": 90,
                      "customerName": "Trần Khách",
                      "phone": "0905666777"
                    }
                    """.formatted(pitchA.getId(), vnTime(tuesday, 18, 0))))
            .andExpect(status().isCreated())
            .andReturn();
        String cancelToken = objectMapper.readTree(bookRes.getResponse().getContentAsString())
            .get("cancelToken").asString();
        long bookingId = bookingRepository.findByCancelToken(cancelToken).orElseThrow().getId();

        mockMvc.perform(get("/api/owner/venues/{id}/bookings/unseen-count", ownerA.venue().getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.count").value(1))
            .andExpect(jsonPath("$.since").isNotEmpty());

        // Chủ sân đánh dấu đã xem -> 204, gọi lại idempotent vẫn 204, count về 0
        mockMvc.perform(post("/api/owner/bookings/{id}/seen", bookingId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token()))
            .andExpect(status().isNoContent());
        mockMvc.perform(post("/api/owner/bookings/{id}/seen", bookingId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token()))
            .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/owner/venues/{id}/bookings/unseen-count", ownerA.venue().getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.count").value(0));

        // Khách tự hủy -> seen_by_owner về false -> unseen-count lại tăng lên 1
        mockMvc.perform(post("/api/public/bookings/{cancelToken}/cancel", cancelToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("CANCELLED"));

        mockMvc.perform(get("/api/owner/venues/{id}/bookings/unseen-count", ownerA.venue().getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.count").value(1));

        // Chủ B không xem được unseen-count hoặc đánh dấu seen booking của chủ A (403); không token (401)
        mockMvc.perform(get("/api/owner/venues/{id}/bookings/unseen-count", ownerA.venue().getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerB.token()))
            .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/owner/bookings/{id}/seen", bookingId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerB.token()))
            .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/owner/venues/{id}/bookings/unseen-count", ownerA.venue().getId()))
            .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/owner/bookings/{id}/seen", bookingId))
            .andExpect(status().isUnauthorized());

        // Kiểm tra kế hoạch thực thi truy vấn unseen-count bằng EXPLAIN
        List<String> planLines = jdbcTemplate.query(
            "EXPLAIN SELECT COUNT(id), MIN(created_at) FROM bookings "
                + "WHERE venue_id = ? AND seen_by_owner = false AND end_at > ?",
            (rs, rowNum) -> rs.getString(1),
            ownerA.venue().getId(),
            java.sql.Timestamp.from(DEFAULT_NOW)
        );
        assertThat(planLines).isNotEmpty();
        System.out.println("EXPLAIN unseen-count:\n" + String.join("\n", planLines));
    }

    @Test
    void createManualBooking_success_inProgressAllowed_ignoresTamperedFields_noPublicLimits_andNoSensitiveLogs()
        throws Exception {
        // Mở cửa Thứ Hai (1), Thứ Ba (2), Thứ Tư (3), Chủ Nhật (7) -> đủ cho 2026-12-28 (T2) và tương lai
        OwnerVenueFixture owner = createOwnerAndVenue(30, List.of(1, 2, 3, 4, 5, 6, 7), true);
        Pitch pitch = createPitch(owner.venue(), "Sân 5A", PitchType.FIVE, true);

        LocalDate monday = LocalDate.of(2026, 12, 28); // DEFAULT_NOW = 09:00 giờ VN
        // 1. Lượt đang diễn ra (08:30-10:00 khi bây giờ là 09:00) -> VẪN cho phép, bỏ qua giá/status/source giả
        Logger appLogger = (Logger) LoggerFactory.getLogger("com.example.minifootballbookingsystem");
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        appLogger.addAppender(appender);
        try {
            MvcResult res = mockMvc.perform(post("/api/owner/venues/{id}/bookings", owner.venue().getId())
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {
                          "pitchId": %d,
                          "startAt": "%s",
                          "durationMin": 90,
                          "customerName": "  Phạm Chủ Sân Đặt  ",
                          "phone": "+84 908 111 222",
                          "teamName": "  FC Gọi Điện  ",
                          "price": 1000,
                          "status": "COMPLETED",
                          "source": "ONLINE"
                        }
                        """.formatted(pitch.getId(), vnTime(monday, 8, 30))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.cancelToken").isString())
                .andExpect(jsonPath("$.pitchId").value(pitch.getId()))
                .andExpect(jsonPath("$.pitchName").value("Sân 5A"))
                .andExpect(jsonPath("$.startTime").value("08:30"))
                .andExpect(jsonPath("$.endTime").value("10:00"))
                .andExpect(jsonPath("$.price").value(600_000))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.source").value("PHONE"))
                .andReturn();

            // Không để lộ cancelToken trong header Location
            assertThat(res.getResponse().getHeader(HttpHeaders.LOCATION)).isNull();

            JsonNode json = objectMapper.readTree(res.getResponse().getContentAsString());
            String cancelToken = json.get("cancelToken").asString();
            long bookingId = json.get("id").asLong();
            assertThat(cancelToken).hasSize(43);

            Booking saved = bookingRepository.findById(bookingId).orElseThrow();
            assertThat(saved.getPhone()).isEqualTo("0908111222");
            assertThat(saved.getCustomerName()).isEqualTo("Phạm Chủ Sân Đặt");
            assertThat(saved.getTeamName()).isEqualTo("FC Gọi Điện");
            assertThat(saved.getSource()).isEqualTo(BookingSource.PHONE);
            assertThat(saved.getSeenByOwner()).isTrue();

            // cancelToken xem được qua GET công khai
            mockMvc.perform(get("/api/public/bookings/{cancelToken}", cancelToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.price").value(600_000));

            String logs = appender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .reduce("", (a, b) -> a + "\n" + b);
            assertThat(logs)
                .doesNotContain(cancelToken)
                .doesNotContain("Phạm Chủ Sân Đặt")
                .doesNotContain("0908111222");
        } finally {
            appLogger.detachAppender(appender);
            appender.stop();
        }

        // 2. Không áp dụng minNotice (bắt đầu sau 30 phút so với now 09:00), maxPendingPerPhone (=2), duration 240 phút
        mockMvc.perform(post("/api/owner/venues/{id}/bookings", owner.venue().getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "pitchId": %d,
                      "startAt": "%s",
                      "durationMin": 30,
                      "customerName": "Khách Đặt Gấp",
                      "phone": "0908111222"
                    }
                    """.formatted(pitch.getId(), vnTime(monday, 10, 0))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.price").value(200_000));

        // Lượt thứ 3 cùng SĐT, vượt maxAdvanceDays (40 ngày tới), duration 240 phút vẫn -> 201
        LocalDate farDate = monday.plusDays(40);
        mockMvc.perform(post("/api/owner/venues/{id}/bookings", owner.venue().getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "pitchId": %d,
                      "startAt": "%s",
                      "durationMin": 240,
                      "customerName": "Khách Đặt Xa",
                      "phone": "0908111222"
                    }
                    """.formatted(pitch.getId(), vnTime(farDate, 20, 0))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.startTime").value("20:00"))
            .andExpect(jsonPath("$.endTime").value("24:00"))
            .andExpect(jsonPath("$.price").value(1_600_000));
    }

    @Test
    void createManualBooking_validation400_notFound404_conflict409_andOwnership() throws Exception {
        OwnerVenueFixture ownerA = createOwnerAndVenue(30, List.of(1, 2), true);
        OwnerVenueFixture ownerB = createOwnerAndVenue(30, List.of(1, 2), true);
        Pitch pitchA = createPitch(ownerA.venue(), "Sân 5A", PitchType.FIVE, true);
        Pitch pitchAInactive = createPitch(ownerA.venue(), "Sân 5 Nghỉ", PitchType.FIVE, false);
        Pitch pitchANoPrice = createPitch(ownerA.venue(), "Sân 7A", PitchType.SEVEN, true);
        Pitch pitchB = createPitch(ownerB.venue(), "Sân 5B", PitchType.FIVE, true);

        LocalDate monday = LocalDate.of(2026, 12, 28);   // DEFAULT_NOW = 09:00
        LocalDate tuesday = LocalDate.of(2026, 12, 29);
        LocalDate wednesday = LocalDate.of(2026, 12, 30); // ngày nghỉ (không có opening_hours)

        // Closure ở 14:00-15:00 Thứ Ba, booking ở 18:00-19:30 Thứ Ba
        Closure closure = new Closure();
        closure.setPitch(pitchA);
        closure.setStartAt(vnTime(tuesday, 14, 0));
        closure.setEndAt(vnTime(tuesday, 15, 0));
        closure.setReason("Bảo trì cỏ");
        createdClosureIds.add(closureRepository.save(closure).getId());

        insertBooking(
            ownerA.venue(), pitchA,
            vnTime(tuesday, 18, 0), vnTime(tuesday, 19, 30),
            600_000, BookingStatus.CONFIRMED, BookingSource.ONLINE, false, DEFAULT_NOW
        );

        // 400: validate từng trường (durationMin không hợp lệ, đã kết thúc ở quá khứ, lệch lưới, ngoài giờ, ngày nghỉ)
        mockMvc.perform(post("/api/owner/venues/{id}/bookings", ownerA.venue().getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"pitchId":%d,"startAt":"%s","durationMin":45,"customerName":"A","phone":"123"}
                    """.formatted(pitchA.getId(), vnTime(tuesday, 10, 0))))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.customerName").isNotEmpty())
            .andExpect(jsonPath("$.errors.phone").isNotEmpty());

        mockMvc.perform(post("/api/owner/venues/{id}/bookings", ownerA.venue().getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"pitchId":%d,"startAt":"%s","durationMin":45,"customerName":"Khách Hợp Lệ","phone":"0901234567"}
                    """.formatted(pitchA.getId(), vnTime(tuesday, 10, 0))))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.durationMin").isNotEmpty());

        mockMvc.perform(post("/api/owner/venues/{id}/bookings", ownerA.venue().getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"pitchId":%d,"startAt":"%s","durationMin":270,"customerName":"Khách Hợp Lệ","phone":"0901234567"}
                    """.formatted(pitchA.getId(), vnTime(tuesday, 10, 0))))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.durationMin").isNotEmpty());

        // Đã kết thúc trong quá khứ (07:30-09:00 == now 09:00)
        mockMvc.perform(post("/api/owner/venues/{id}/bookings", ownerA.venue().getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"pitchId":%d,"startAt":"%s","durationMin":90,"customerName":"Khách Quá Khứ","phone":"0901234567"}
                    """.formatted(pitchA.getId(), vnTime(monday, 7, 30))))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.startAt").isNotEmpty());

        // Lệch lưới (10:15 với step 30)
        mockMvc.perform(post("/api/owner/venues/{id}/bookings", ownerA.venue().getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"pitchId":%d,"startAt":"%s","durationMin":60,"customerName":"Khách Lệch Lưới","phone":"0901234567"}
                    """.formatted(pitchA.getId(), vnTime(tuesday, 10, 15))))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.startAt").isNotEmpty());

        // Vượt giờ đóng cửa (23:30 + 60 > 24:00)
        mockMvc.perform(post("/api/owner/venues/{id}/bookings", ownerA.venue().getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"pitchId":%d,"startAt":"%s","durationMin":60,"customerName":"Khách Quá Giờ","phone":"0901234567"}
                    """.formatted(pitchA.getId(), vnTime(tuesday, 23, 30))))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.startAt").isNotEmpty());

        // Ngày nghỉ (Thứ Tư)
        mockMvc.perform(post("/api/owner/venues/{id}/bookings", ownerA.venue().getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"pitchId":%d,"startAt":"%s","durationMin":60,"customerName":"Khách Ngày Nghỉ","phone":"0901234567"}
                    """.formatted(pitchA.getId(), vnTime(wednesday, 10, 0))))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.startAt").isNotEmpty());

        // 409 phân biệt trùng booking và bảo trì sân và thiếu quy tắc giá
        mockMvc.perform(post("/api/owner/venues/{id}/bookings", ownerA.venue().getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"pitchId":%d,"startAt":"%s","durationMin":60,"customerName":"Khách Trùng Đóng","phone":"0901234567"}
                    """.formatted(pitchA.getId(), vnTime(tuesday, 14, 0))))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.detail").value(BookingService.OVERLAP_CLOSURE_MESSAGE));

        mockMvc.perform(post("/api/owner/venues/{id}/bookings", ownerA.venue().getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"pitchId":%d,"startAt":"%s","durationMin":60,"customerName":"Khách Trùng Đặt","phone":"0901234567"}
                    """.formatted(pitchA.getId(), vnTime(tuesday, 18, 30))))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.detail").value(BookingService.OVERLAP_BOOKING_MESSAGE));

        mockMvc.perform(post("/api/owner/venues/{id}/bookings", ownerA.venue().getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"pitchId":%d,"startAt":"%s","durationMin":60,"customerName":"Khách Thiếu Giá","phone":"0901234567"}
                    """.formatted(pitchANoPrice.getId(), vnTime(tuesday, 10, 0))))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.detail").value(BookingService.OWNER_PRICE_NOT_AVAILABLE_MESSAGE));

        // 404: sân của cụm khác hoặc sân inactive
        mockMvc.perform(post("/api/owner/venues/{id}/bookings", ownerA.venue().getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"pitchId":%d,"startAt":"%s","durationMin":60,"customerName":"Khách Sai Sân","phone":"0901234567"}
                    """.formatted(pitchB.getId(), vnTime(tuesday, 10, 0))))
            .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/owner/venues/{id}/bookings", ownerA.venue().getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"pitchId":%d,"startAt":"%s","durationMin":60,"customerName":"Khách Sân Tắt","phone":"0901234567"}
                    """.formatted(pitchAInactive.getId(), vnTime(tuesday, 10, 0))))
            .andExpect(status().isNotFound());

        // 403 / 401
        mockMvc.perform(post("/api/owner/venues/{id}/bookings", ownerA.venue().getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerB.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"pitchId":%d,"startAt":"%s","durationMin":60,"customerName":"Khách Trái Quyền","phone":"0901234567"}
                    """.formatted(pitchA.getId(), vnTime(tuesday, 10, 0))))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/owner/venues/{id}/bookings", ownerA.venue().getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"pitchId":%d,"startAt":"%s","durationMin":60,"customerName":"Khách Không Token","phone":"0901234567"}
                    """.formatted(pitchA.getId(), vnTime(tuesday, 10, 0))))
            .andExpect(status().isUnauthorized());
    }
}
