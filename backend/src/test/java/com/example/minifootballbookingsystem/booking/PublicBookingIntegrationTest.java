package com.example.minifootballbookingsystem.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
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
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, PublicBookingIntegrationTest.MutableClockConfig.class})
class PublicBookingIntegrationTest {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    /** 2026-12-28 09:00 giờ Việt Nam (Thứ Hai, weekday = 1). */
    private static final Instant DEFAULT_NOW = Instant.parse("2026-12-28T02:00:00Z");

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

    @Autowired
    private MockMvc mockMvc;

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
    private ClosureRepository closureRepository;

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

    private String uniqueSuffix() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private User createOwner() {
        User user = new User(
            "book-" + uniqueSuffix() + "@example.com",
            "$2a$10$dummyhashdummyhashdummyhashdummyhashdummyhashdummyha",
            Role.OWNER,
            "0901234567",
            DEFAULT_NOW
        );
        User saved = userRepository.save(user);
        createdUserIds.add(saved.getId());
        return saved;
    }

    private Venue createVenue(
        User owner,
        String name,
        int slotStepMin,
        int minNoticeMin,
        int maxAdvanceDays,
        int cancelBeforeHours,
        int maxPendingPerPhone
    ) {
        Venue venue = new Venue();
        venue.setOwner(owner);
        venue.setName(name);
        venue.setSlug("san-book-" + uniqueSuffix());
        venue.setAddress("456 Đường Test, TP.HCM");
        venue.setPhone("0901234567");
        venue.setTimezone("Asia/Ho_Chi_Minh");
        venue.setSlotStepMin(slotStepMin);
        venue.setMinNoticeMin(minNoticeMin);
        venue.setMaxAdvanceDays(maxAdvanceDays);
        venue.setCancelBeforeHours(cancelBeforeHours);
        venue.setMaxPendingPerPhone(maxPendingPerPhone);
        venue.setCreatedAt(DEFAULT_NOW);
        Venue saved = venueRepository.save(venue);
        createdVenueIds.add(saved.getId());
        return saved;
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

    private void addOpeningHour(Venue venue, int weekday, String open, String close) {
        OpeningHour oh = new OpeningHour();
        oh.setVenue(venue);
        oh.setWeekday((short) weekday);
        oh.setOpenTime(TimeOfDay.parse(open));
        oh.setCloseTime(TimeOfDay.parse(close));
        OpeningHour saved = openingHourRepository.save(oh);
        createdOpeningHourIds.add(saved.getId());
    }

    private void addPriceRule(
        Venue venue,
        PitchType type,
        List<Integer> weekdays,
        String start,
        String end,
        int pricePerHour,
        String label
    ) {
        PriceRule rule = new PriceRule();
        rule.setVenue(venue);
        rule.setPitchType(type);
        rule.setWeekdays(weekdays.stream().map(Integer::shortValue).toList());
        rule.setStartTime(TimeOfDay.parse(start));
        rule.setEndTime(TimeOfDay.parse(end));
        rule.setPricePerHour(pricePerHour);
        rule.setLabel(label);
        PriceRule saved = priceRuleRepository.save(rule);
        createdPriceRuleIds.add(saved.getId());
    }

    private Closure createClosure(Pitch pitch, Instant startAt, Instant endAt, String reason) {
        Closure closure = new Closure();
        closure.setPitch(pitch);
        closure.setStartAt(startAt);
        closure.setEndAt(endAt);
        closure.setReason(reason);
        Closure saved = closureRepository.save(closure);
        createdClosureIds.add(saved.getId());
        return saved;
    }

    private Booking insertBookingDirect(
        Venue venue,
        Pitch pitch,
        Instant startAt,
        Instant endAt,
        BookingStatus status,
        String phone
    ) {
        Booking booking = new Booking();
        booking.setVenue(venue);
        booking.setPitch(pitch);
        booking.setCustomerName("Khách Fixture");
        booking.setPhone(phone);
        booking.setStartAt(startAt);
        booking.setEndAt(endAt);
        booking.setPrice(300_000);
        booking.setStatus(status);
        booking.setSource(BookingSource.ONLINE);
        booking.setCancelToken("fix-" + UUID.randomUUID());
        booking.setSeenByOwner(false);
        booking.setCreatedAt(DEFAULT_NOW);
        return bookingRepository.saveAndFlush(booking);
    }

    private static Instant vnTime(LocalDate date, int hour, int minute) {
        return date.atTime(hour, minute).atZone(VN_ZONE).toInstant();
    }

    private static Instant vnTime(LocalDate date, int hour, int minute, int second) {
        return date.atTime(hour, minute, second).atZone(VN_ZONE).toInstant();
    }

    private static List<String> startTimes(JsonNode pitchNode) {
        List<String> times = new ArrayList<>();
        for (JsonNode slot : pitchNode.get("slots")) {
            times.add(slot.get("startTime").asString());
        }
        return times;
    }

    private static JsonNode findSlot(JsonNode pitchNode, String startTime) {
        for (JsonNode slot : pitchNode.get("slots")) {
            if (startTime.equals(slot.get("startTime").asString())) {
                return slot;
            }
        }
        return null;
    }

    private String bookingPayload(Long pitchId, Instant startAt, int durationMin, String name, String phone, String team) {
        String teamJson = team == null ? "null" : "\"" + team + "\"";
        return """
            {
              "pitchId": %d,
              "startAt": "%s",
              "durationMin": %d,
              "customerName": "%s",
              "phone": "%s",
              "teamName": %s
            }
            """.formatted(pitchId, startAt.toString(), durationMin, name, phone, teamJson);
    }

    @Test
    void createBookingSuccess_matchesAvailabilityPrice_persistsNormalizedData_andReturns201WithLocation() throws Exception {
        User owner = createOwner();
        Venue venue = createVenue(owner, "Sân Bóng Mini Demo Test", 30, 60, 30, 24, 3);
        Pitch pitch = createPitch(venue, "Sân 5A", PitchType.FIVE, true);

        LocalDate tuesday = LocalDate.of(2026, 12, 29); // weekday = 2
        addOpeningHour(venue, 2, "06:00", "24:00");
        addPriceRule(venue, PitchType.FIVE, List.of(2), "06:00", "17:00", 200_000, "Thường");
        addPriceRule(venue, PitchType.FIVE, List.of(2), "17:00", "22:30", 400_000, "Cao điểm");
        addPriceRule(venue, PitchType.FIVE, List.of(2), "22:30", "24:00", 350_000, "Khuya");

        // Lấy giá từ availability trước để kiểm chứng nhất quán
        MvcResult availRes = mockMvc.perform(get("/api/public/venues/{slug}/availability", venue.getSlug())
                .param("date", tuesday.toString())
                .param("durationMin", "90"))
            .andExpect(status().isOk())
            .andReturn();
        JsonNode pitchAvail = objectMapper.readTree(availRes.getResponse().getContentAsString()).get("pitches").get(0);
        int expectedPeakPrice = findSlot(pitchAvail, "18:00").get("price").asInt();
        int expectedLatePrice = findSlot(pitchAvail, "22:30").get("price").asInt();

        // Đặt khung 18:00-19:30 không cần token, teamName rỗng coi như null, SĐT có +84
        Instant start18 = vnTime(tuesday, 18, 0);
        MvcResult bookRes = mockMvc.perform(post("/api/public/venues/{slug}/bookings", venue.getSlug())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingPayload(pitch.getId(), start18, 90, "  Nguyễn Văn An  ", "+84 901 234 567", "   ")))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("CONFIRMED"))
            .andExpect(jsonPath("$.venue.name").value("Sân Bóng Mini Demo Test"))
            .andExpect(jsonPath("$.venue.slug").value(venue.getSlug()))
            .andExpect(jsonPath("$.pitch.name").value("Sân 5A"))
            .andExpect(jsonPath("$.pitch.type").value("FIVE"))
            .andExpect(jsonPath("$.startTime").value("18:00"))
            .andExpect(jsonPath("$.endTime").value("19:30"))
            .andExpect(jsonPath("$.durationMin").value(90))
            .andExpect(jsonPath("$.price").value(expectedPeakPrice))
            .andExpect(jsonPath("$.customerName").value("Nguyễn Văn An"))
            .andExpect(jsonPath("$.teamName").isEmpty())
            .andReturn();

        JsonNode body = objectMapper.readTree(bookRes.getResponse().getContentAsString());
        String cancelToken = body.get("cancelToken").asString();
        assertThat(cancelToken).hasSize(43).matches("^[A-Za-z0-9_-]{43}$");
        assertThat(bookRes.getResponse().getHeader(HttpHeaders.LOCATION))
            .isEqualTo("/api/public/bookings/" + cancelToken);
        assertThat(Instant.parse(body.get("startAt").asString())).isEqualTo(start18);
        assertThat(Instant.parse(body.get("endAt").asString())).isEqualTo(vnTime(tuesday, 19, 30));
        assertThat(Instant.parse(body.get("cancelDeadline").asString()))
            .isEqualTo(start18.minus(Duration.ofHours(24)));

        // Kiểm tra DB trực tiếp
        Booking persisted = bookingRepository.findAll().stream()
            .filter(b -> cancelToken.equals(b.getCancelToken()))
            .findFirst()
            .orElseThrow();
        assertThat(persisted.getPrice()).isEqualTo(expectedPeakPrice);
        assertThat(persisted.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(persisted.getSource()).isEqualTo(BookingSource.ONLINE);
        assertThat(persisted.getPhone()).isEqualTo("0901234567");
        assertThat(persisted.getCustomerName()).isEqualTo("Nguyễn Văn An");
        assertThat(persisted.getTeamName()).isNull();
        assertThat(persisted.getCancelToken()).hasSize(43);
        assertThat(persisted.getSeenByOwner()).isFalse();

        // Đặt khung 22:30-24:00 kiểm chứng endTime = "24:00" và khớp giá availability
        Instant start2230 = vnTime(tuesday, 22, 30);
        mockMvc.perform(post("/api/public/venues/{slug}/bookings", venue.getSlug())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingPayload(pitch.getId(), start2230, 90, "Trần Bình", "0902 222 333", "FC Đêm")))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.startTime").value("22:30"))
            .andExpect(jsonPath("$.endTime").value("24:00"))
            .andExpect(jsonPath("$.price").value(expectedLatePrice))
            .andExpect(jsonPath("$.teamName").value("FC Đêm"));
    }

    @Test
    void ignoresTamperedClientFieldsLikePriceStatusSourceOwnerIdVenueId() throws Exception {
        User owner = createOwner();
        Venue venue = createVenue(owner, "Sân Test Bỏ Qua Trường Giả", 30, 60, 30, 24, 3);
        Pitch pitch = createPitch(venue, "Sân 5A", PitchType.FIVE, true);

        LocalDate tuesday = LocalDate.of(2026, 12, 29);
        addOpeningHour(venue, 2, "06:00", "24:00");
        addPriceRule(venue, PitchType.FIVE, List.of(2), "06:00", "24:00", 400_000, "Đồng giá");

        Instant startAt = vnTime(tuesday, 18, 0);
        String tamperedBody = """
            {
              "pitchId": %d,
              "startAt": "%s",
              "durationMin": 90,
              "customerName": "Lê Minh",
              "phone": "0903111222",
              "teamName": "FC Thật",
              "price": 1000,
              "status": "COMPLETED",
              "source": "PHONE",
              "ownerId": 99999,
              "venueId": 99999,
              "seenByOwner": true,
              "cancelToken": "fake-client-token"
            }
            """.formatted(pitch.getId(), startAt);

        MvcResult result = mockMvc.perform(post("/api/public/venues/{slug}/bookings", venue.getSlug())
                .contentType(MediaType.APPLICATION_JSON)
                .content(tamperedBody))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.price").value(600_000))
            .andExpect(jsonPath("$.status").value("CONFIRMED"))
            .andReturn();

        String cancelToken = objectMapper.readTree(result.getResponse().getContentAsString())
            .get("cancelToken").asString();
        assertThat(cancelToken).isNotEqualTo("fake-client-token").hasSize(43);

        Booking saved = bookingRepository.findAll().stream()
            .filter(b -> cancelToken.equals(b.getCancelToken()))
            .findFirst()
            .orElseThrow();
        assertThat(saved.getVenue().getId()).isEqualTo(venue.getId());
        assertThat(saved.getPrice()).isEqualTo(600_000);
        assertThat(saved.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(saved.getSource()).isEqualTo(BookingSource.ONLINE);
        assertThat(saved.getSeenByOwner()).isFalse();
    }

    @Test
    void validationErrorsReturn400WithFieldErrors() throws Exception {
        User owner = createOwner();
        Venue venue30 = createVenue(owner, "Sân Bước 30", 30, 60, 14, 24, 3);
        Pitch pitch30 = createPitch(venue30, "Sân 5A", PitchType.FIVE, true);

        Venue venue60 = createVenue(owner, "Sân Bước 60", 60, 60, 14, 24, 3);
        Pitch pitch60 = createPitch(venue60, "Sân 5B", PitchType.FIVE, true);

        LocalDate today = LocalDate.of(2026, 12, 28); // Thứ Hai (weekday = 1), DEFAULT_NOW = 09:00 VN
        LocalDate tuesday = LocalDate.of(2026, 12, 29); // Thứ Ba (weekday = 2)
        // Thứ Tư (weekday = 3) không thêm opening_hours -> ngày nghỉ
        addOpeningHour(venue30, 1, "06:00", "24:00");
        addOpeningHour(venue30, 2, "06:00", "22:00");
        addPriceRule(venue30, PitchType.FIVE, List.of(1, 2), "06:00", "24:00", 300_000, "Đồng giá");

        addOpeningHour(venue60, 2, "06:00", "24:00");
        addPriceRule(venue60, PitchType.FIVE, List.of(2), "06:00", "24:00", 300_000, "Đồng giá");

        Instant validStart = vnTime(tuesday, 18, 0);

        // customerName ngắn (1 ký tự) và dài (101 ký tự)
        mockMvc.perform(post("/api/public/venues/{slug}/bookings", venue30.getSlug())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingPayload(pitch30.getId(), validStart, 60, "A", "0901234567", null)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.customerName").exists());

        mockMvc.perform(post("/api/public/venues/{slug}/bookings", venue30.getSlug())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingPayload(pitch30.getId(), validStart, 60, "A".repeat(101), "0901234567", null)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.customerName").exists());

        // phone thiếu / rỗng / sai định dạng
        mockMvc.perform(post("/api/public/venues/{slug}/bookings", venue30.getSlug())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingPayload(pitch30.getId(), validStart, 60, "Nguyễn An", "", null)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.phone").exists());

        mockMvc.perform(post("/api/public/venues/{slug}/bookings", venue30.getSlug())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingPayload(pitch30.getId(), validStart, 60, "Nguyễn An", "12345", null)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.phone").exists());

        // teamName > 80 ký tự
        mockMvc.perform(post("/api/public/venues/{slug}/bookings", venue30.getSlug())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingPayload(pitch30.getId(), validStart, 60, "Nguyễn An", "0901234567", "T".repeat(81))))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.teamName").exists());

        // thiếu pitchId
        mockMvc.perform(post("/api/public/venues/{slug}/bookings", venue30.getSlug())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "startAt": "%s",
                      "durationMin": 60,
                      "customerName": "Nguyễn An",
                      "phone": "0901234567"
                    }
                    """.formatted(validStart)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.pitchId").exists());

        // durationMin = 45, 150
        mockMvc.perform(post("/api/public/venues/{slug}/bookings", venue30.getSlug())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingPayload(pitch30.getId(), validStart, 45, "Nguyễn An", "0901234567", null)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.durationMin").exists());

        mockMvc.perform(post("/api/public/venues/{slug}/bookings", venue30.getSlug())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingPayload(pitch30.getId(), validStart, 150, "Nguyễn An", "0901234567", null)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.durationMin").exists());

        // durationMin không chia hết slotStepMin (90 trên cụm bước 60)
        mockMvc.perform(post("/api/public/venues/{slug}/bookings", venue60.getSlug())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingPayload(pitch60.getId(), validStart, 90, "Nguyễn An", "0901234567", null)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.durationMin").exists());

        // startAt lệch lưới (18:15 và 18:00:30 trên bước 30)
        mockMvc.perform(post("/api/public/venues/{slug}/bookings", venue30.getSlug())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingPayload(pitch30.getId(), vnTime(tuesday, 18, 15), 60, "Nguyễn An", "0901234567", null)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.startAt").exists());

        mockMvc.perform(post("/api/public/venues/{slug}/bookings", venue30.getSlug())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingPayload(pitch30.getId(), vnTime(tuesday, 18, 0, 30), 60, "Nguyễn An", "0901234567", null)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.startAt").exists());

        // startAt quá khứ (08:30 khi bây giờ 09:00)
        mockMvc.perform(post("/api/public/venues/{slug}/bookings", venue30.getSlug())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingPayload(pitch30.getId(), vnTime(today, 8, 30), 60, "Nguyễn An", "0901234567", null)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.startAt").exists());

        // startAt trong khoảng minNotice (09:30 khi bây giờ 09:00, minNotice=60p)
        mockMvc.perform(post("/api/public/venues/{slug}/bookings", venue30.getSlug())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingPayload(pitch30.getId(), vnTime(today, 9, 30), 60, "Nguyễn An", "0901234567", null)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.startAt").exists());

        // startAt vượt maxAdvanceDays (today + 15 khi maxAdvanceDays = 14)
        mockMvc.perform(post("/api/public/venues/{slug}/bookings", venue30.getSlug())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingPayload(pitch30.getId(), vnTime(today.plusDays(15), 18, 0), 60, "Nguyễn An", "0901234567", null)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.startAt").exists());

        // startAt ngoài giờ mở cửa (trước 06:00 và kết thúc sau 22:00)
        mockMvc.perform(post("/api/public/venues/{slug}/bookings", venue30.getSlug())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingPayload(pitch30.getId(), vnTime(tuesday, 5, 30), 60, "Nguyễn An", "0901234567", null)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.startAt").exists());

        mockMvc.perform(post("/api/public/venues/{slug}/bookings", venue30.getSlug())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingPayload(pitch30.getId(), vnTime(tuesday, 21, 30), 60, "Nguyễn An", "0901234567", null)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.startAt").exists());

        // ngày nghỉ (Thứ Tư 2026-12-30) -> 400 với thông báo riêng
        MvcResult closedRes = mockMvc.perform(post("/api/public/venues/{slug}/bookings", venue30.getSlug())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingPayload(pitch30.getId(), vnTime(LocalDate.of(2026, 12, 30), 18, 0), 60, "Nguyễn An", "0901234567", null)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.startAt").exists())
            .andReturn();
        String closedMsg = objectMapper.readTree(closedRes.getResponse().getContentAsString())
            .get("errors").get("startAt").asString();
        assertThat(closedMsg).contains("nghỉ");
    }

    @Test
    void notFoundForUnknownSlug_pitchOfAnotherVenue_andInactivePitch() throws Exception {
        User owner = createOwner();
        Venue venueA = createVenue(owner, "Cụm A", 30, 60, 30, 24, 3);
        createPitch(venueA, "Sân A Active", PitchType.FIVE, true);
        Pitch inactivePitchA = createPitch(venueA, "Sân A Tắt", PitchType.FIVE, false);

        Venue venueB = createVenue(owner, "Cụm B", 30, 60, 30, 24, 3);
        Pitch pitchB = createPitch(venueB, "Sân B", PitchType.FIVE, true);

        Instant startAt = vnTime(LocalDate.of(2026, 12, 29), 18, 0);

        // Slug lạ -> 404
        mockMvc.perform(post("/api/public/venues/{slug}/bookings", "khong-ton-tai-" + uniqueSuffix())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingPayload(pitchB.getId(), startAt, 60, "Nguyễn An", "0901234567", null)))
            .andExpect(status().isNotFound());

        // Sân của cụm khác -> 404 (cùng thông báo như sân tắt)
        MvcResult otherRes = mockMvc.perform(post("/api/public/venues/{slug}/bookings", venueA.getSlug())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingPayload(pitchB.getId(), startAt, 60, "Nguyễn An", "0901234567", null)))
            .andExpect(status().isNotFound())
            .andReturn();

        // Sân active = false -> 404
        MvcResult inactiveRes = mockMvc.perform(post("/api/public/venues/{slug}/bookings", venueA.getSlug())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingPayload(inactivePitchA.getId(), startAt, 60, "Nguyễn An", "0901234567", null)))
            .andExpect(status().isNotFound())
            .andReturn();

        String otherDetail = objectMapper.readTree(otherRes.getResponse().getContentAsString()).get("detail").asString();
        String inactiveDetail = objectMapper.readTree(inactiveRes.getResponse().getContentAsString()).get("detail").asString();
        assertThat(otherDetail).isEqualTo(inactiveDetail);
    }

    @Test
    void conflictForOverlappingBooking_overlappingClosure_missingPrice_andAllowsCancelledAndTouching() throws Exception {
        User owner = createOwner();
        Venue venue = createVenue(owner, "Sân Test Xung Đột", 30, 60, 30, 24, 10);
        Pitch pitch = createPitch(venue, "Sân 5A", PitchType.FIVE, true);

        LocalDate tuesday = LocalDate.of(2026, 12, 29);
        addOpeningHour(venue, 2, "06:00", "24:00");
        // Thiếu quy tắc giá trong khung 10:00-12:00
        addPriceRule(venue, PitchType.FIVE, List.of(2), "12:00", "24:00", 300_000, "Chiều tối");

        // Closure 14:00-15:00
        createClosure(pitch, vnTime(tuesday, 14, 0), vnTime(tuesday, 15, 0), "Bảo trì đèn");
        // Booking CANCELLED 16:00-17:00 không được chặn
        insertBookingDirect(venue, pitch, vnTime(tuesday, 16, 0), vnTime(tuesday, 17, 0),
            BookingStatus.CANCELLED, "0909999999");

        // Đặt 18:00-19:00 thành công
        mockMvc.perform(post("/api/public/venues/{slug}/bookings", venue.getSlug())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingPayload(pitch.getId(), vnTime(tuesday, 18, 0), 60, "Khách 1", "0901111111", null)))
            .andExpect(status().isCreated());

        // Chạm sát 19:00-20:00 thành công
        mockMvc.perform(post("/api/public/venues/{slug}/bookings", venue.getSlug())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingPayload(pitch.getId(), vnTime(tuesday, 19, 0), 60, "Khách 2", "0902222222", null)))
            .andExpect(status().isCreated());

        // Trùng booking 18:30-19:30 -> 409 với thông báo booking
        mockMvc.perform(post("/api/public/venues/{slug}/bookings", venue.getSlug())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingPayload(pitch.getId(), vnTime(tuesday, 18, 30), 60, "Khách 3", "0903333333", null)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.detail").value(BookingService.OVERLAP_BOOKING_MESSAGE));

        // Chồng closure 14:30-15:30 -> 409 với thông báo closure (khác thông báo booking)
        mockMvc.perform(post("/api/public/venues/{slug}/bookings", venue.getSlug())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingPayload(pitch.getId(), vnTime(tuesday, 14, 30), 60, "Khách 4", "0904444444", null)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.detail").value(BookingService.OVERLAP_CLOSURE_MESSAGE));
        assertThat(BookingService.OVERLAP_CLOSURE_MESSAGE).isNotEqualTo(BookingService.OVERLAP_BOOKING_MESSAGE);

        // Thiếu giá 10:00-11:00 -> 409 với thông báo chưa có giá
        mockMvc.perform(post("/api/public/venues/{slug}/bookings", venue.getSlug())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingPayload(pitch.getId(), vnTime(tuesday, 10, 0), 60, "Khách 5", "0905555555", null)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.detail").value(BookingService.PRICE_NOT_AVAILABLE_MESSAGE));

        // Đặt đè lên khung CANCELLED 16:00-17:00 -> 201
        mockMvc.perform(post("/api/public/venues/{slug}/bookings", venue.getSlug())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingPayload(pitch.getId(), vnTime(tuesday, 16, 0), 60, "Khách 6", "0906666666", null)))
            .andExpect(status().isCreated());

        // Kiểm chứng exclusion constraint no_overlapping_bookings trực tiếp ở DB
        assertThatThrownBy(() -> insertBookingDirect(
            venue,
            pitch,
            vnTime(tuesday, 18, 0),
            vnTime(tuesday, 19, 0),
            BookingStatus.CONFIRMED,
            "0907777777"
        ))
            .isInstanceOf(DataIntegrityViolationException.class)
            .hasMessageContaining("no_overlapping_bookings");
    }

    @Test
    void rateLimit429WhenExceedingMaxPendingPerPhone() throws Exception {
        User owner = createOwner();
        Venue venue = createVenue(owner, "Sân Giới Hạn Lượt Chờ", 30, 60, 30, 24, 2);
        Pitch pitch = createPitch(venue, "Sân 5A", PitchType.FIVE, true);

        Venue otherVenue = createVenue(owner, "Sân Cụm Khác", 30, 60, 30, 24, 2);
        Pitch otherPitch = createPitch(otherVenue, "Sân 5B", PitchType.FIVE, true);

        LocalDate tuesday = LocalDate.of(2026, 12, 29);
        addOpeningHour(venue, 2, "06:00", "24:00");
        addPriceRule(venue, PitchType.FIVE, List.of(2), "06:00", "24:00", 300_000, "Đồng giá");
        addOpeningHour(otherVenue, 2, "06:00", "24:00");
        addPriceRule(otherVenue, PitchType.FIVE, List.of(2), "06:00", "24:00", 300_000, "Đồng giá");

        // Đặt 2 lượt bằng hai định dạng của cùng SĐT -> 201
        mockMvc.perform(post("/api/public/venues/{slug}/bookings", venue.getSlug())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingPayload(pitch.getId(), vnTime(tuesday, 8, 0), 60, "Khách A", "+84 901 234 567", null)))
            .andExpect(status().isCreated());

        mockMvc.perform(post("/api/public/venues/{slug}/bookings", venue.getSlug())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingPayload(pitch.getId(), vnTime(tuesday, 10, 0), 60, "Khách A", "0901 234 567", null)))
            .andExpect(status().isCreated());

        // Lượt thứ 3 cùng SĐT (84901234567) -> 429 nêu rõ giới hạn 2
        MvcResult limitRes = mockMvc.perform(post("/api/public/venues/{slug}/bookings", venue.getSlug())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingPayload(pitch.getId(), vnTime(tuesday, 12, 0), 60, "Khách A", "84901234567", null)))
            .andExpect(status().isTooManyRequests())
            .andReturn();
        assertThat(objectMapper.readTree(limitRes.getResponse().getContentAsString()).get("detail").asString())
            .contains("2");

        // Cùng SĐT đó ở cụm sân khác -> vẫn 201
        mockMvc.perform(post("/api/public/venues/{slug}/bookings", otherVenue.getSlug())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingPayload(otherPitch.getId(), vnTime(tuesday, 12, 0), 60, "Khách A", "0901234567", null)))
            .andExpect(status().isCreated());

        // SĐT khác có 1 booking đã qua + 1 booking CANCELLED + 1 CONFIRMED tương lai -> vẫn đặt được lượt thứ 2
        String phone2 = "0908888777";
        insertBookingDirect(venue, pitch, DEFAULT_NOW.minus(Duration.ofHours(3)), DEFAULT_NOW.minus(Duration.ofHours(2)),
            BookingStatus.CONFIRMED, phone2);
        insertBookingDirect(venue, pitch, vnTime(tuesday, 14, 0), vnTime(tuesday, 15, 0),
            BookingStatus.CANCELLED, phone2);
        insertBookingDirect(venue, pitch, vnTime(tuesday, 15, 0), vnTime(tuesday, 16, 0),
            BookingStatus.CONFIRMED, phone2);

        mockMvc.perform(post("/api/public/venues/{slug}/bookings", venue.getSlug())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingPayload(pitch.getId(), vnTime(tuesday, 16, 0), 60, "Khách B", phone2, null)))
            .andExpect(status().isCreated());
    }

    @Test
    void bookingUpdatesAvailabilityImmediately_keepingTouchingSlots() throws Exception {
        User owner = createOwner();
        Venue venue = createVenue(owner, "Sân Đồng Bộ Availability", 30, 60, 30, 24, 3);
        Pitch pitch = createPitch(venue, "Sân 5A", PitchType.FIVE, true);

        LocalDate tuesday = LocalDate.of(2026, 12, 29);
        addOpeningHour(venue, 2, "06:00", "24:00");
        addPriceRule(venue, PitchType.FIVE, List.of(2), "06:00", "24:00", 300_000, "Đồng giá");

        mockMvc.perform(post("/api/public/venues/{slug}/bookings", venue.getSlug())
                .contentType(MediaType.APPLICATION_JSON)
                .content(bookingPayload(pitch.getId(), vnTime(tuesday, 18, 0), 90, "Khách Availability", "0901999888", null)))
            .andExpect(status().isCreated());

        MvcResult availRes = mockMvc.perform(get("/api/public/venues/{slug}/availability", venue.getSlug())
                .param("date", tuesday.toString())
                .param("durationMin", "60"))
            .andExpect(status().isOk())
            .andReturn();

        List<String> times = startTimes(
            objectMapper.readTree(availRes.getResponse().getContentAsString()).get("pitches").get(0)
        );
        assertThat(times).contains("17:00", "19:30");
        assertThat(times).doesNotContain("17:30", "18:00", "18:30", "19:00");
    }

    @Test
    void responseAndLogsDoNotLeakBookingIdPhoneOwnerIdOrCancelToken() throws Exception {
        User owner = createOwner();
        Venue venue = createVenue(owner, "Sân Riêng Tư T12", 30, 60, 30, 24, 3);
        Pitch pitch = createPitch(venue, "Sân 5A", PitchType.FIVE, true);

        LocalDate tuesday = LocalDate.of(2026, 12, 29);
        addOpeningHour(venue, 2, "06:00", "24:00");
        addPriceRule(venue, PitchType.FIVE, List.of(2), "06:00", "24:00", 300_000, "Đồng giá");

        Logger appLogger = (Logger) LoggerFactory.getLogger("com.example.minifootballbookingsystem");
        ListAppender<ILoggingEvent> listAppender = new ListAppender<>();
        listAppender.start();
        appLogger.addAppender(listAppender);

        try {
            MvcResult result = mockMvc.perform(post("/api/public/venues/{slug}/bookings", venue.getSlug())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(bookingPayload(
                        pitch.getId(),
                        vnTime(tuesday, 18, 0),
                        60,
                        "Khách Riêng Tư T12",
                        "0988777666",
                        "FC Riêng Tư"
                    )))
                .andExpect(status().isCreated())
                .andReturn();

            String rawResponse = result.getResponse().getContentAsString();
            String cancelToken = objectMapper.readTree(rawResponse).get("cancelToken").asString();

            assertThat(rawResponse)
                .doesNotContain("bookingId")
                .doesNotContain("\"id\":")
                .doesNotContain("phone")
                .doesNotContain("ownerId")
                .doesNotContain("0988777666")
                .doesNotContain("777666");

            String allLogs = listAppender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .reduce("", (a, b) -> a + "\n" + b);

            assertThat(allLogs)
                .doesNotContain(cancelToken)
                .doesNotContain("Khách Riêng Tư T12")
                .doesNotContain("0988777666");
        } finally {
            appLogger.detachAppender(listAppender);
            listAppender.stop();
        }
    }
}
