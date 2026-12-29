package com.example.minifootballbookingsystem.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.minifootballbookingsystem.TestcontainersConfiguration;
import com.example.minifootballbookingsystem.auth.entity.Role;
import com.example.minifootballbookingsystem.auth.entity.User;
import com.example.minifootballbookingsystem.auth.repository.UserRepository;
import com.example.minifootballbookingsystem.booking.entity.Booking;
import com.example.minifootballbookingsystem.booking.entity.BookingSource;
import com.example.minifootballbookingsystem.booking.entity.BookingStatus;
import com.example.minifootballbookingsystem.booking.repository.BookingRepository;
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
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, PublicAvailabilityIntegrationTest.MutableClockConfig.class})
class PublicAvailabilityIntegrationTest {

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

    private final List<Long> createdBookingIds = new ArrayList<>();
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
        if (!createdBookingIds.isEmpty()) {
            bookingRepository.deleteAllById(createdBookingIds);
            createdBookingIds.clear();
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
            "avail-" + uniqueSuffix() + "@example.com",
            "$2a$10$dummyhashdummyhashdummyhashdummyhashdummyhashdummyha",
            Role.OWNER,
            "0901234567",
            DEFAULT_NOW
        );
        User saved = userRepository.save(user);
        createdUserIds.add(saved.getId());
        return saved;
    }

    private Venue createVenue(User owner, String name, int slotStepMin, int minNoticeMin, int maxAdvanceDays) {
        Venue venue = new Venue();
        venue.setOwner(owner);
        venue.setName(name);
        venue.setSlug("san-avail-" + uniqueSuffix());
        venue.setAddress("123 Đường Test, TP.HCM");
        venue.setPhone("0901234567");
        venue.setTimezone("Asia/Ho_Chi_Minh");
        venue.setSlotStepMin(slotStepMin);
        venue.setMinNoticeMin(minNoticeMin);
        venue.setMaxAdvanceDays(maxAdvanceDays);
        venue.setCancelBeforeHours(24);
        venue.setMaxPendingPerPhone(3);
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

    private Booking createBooking(
        Venue venue,
        Pitch pitch,
        Instant startAt,
        Instant endAt,
        BookingStatus status,
        String customerName,
        String phone,
        String teamName
    ) {
        Booking booking = new Booking();
        booking.setVenue(venue);
        booking.setPitch(pitch);
        booking.setCustomerName(customerName);
        booking.setPhone(phone);
        booking.setTeamName(teamName);
        booking.setStartAt(startAt);
        booking.setEndAt(endAt);
        booking.setPrice(300000);
        booking.setStatus(status);
        booking.setSource(BookingSource.ONLINE);
        booking.setCancelToken("tok-" + UUID.randomUUID());
        booking.setSeenByOwner(false);
        booking.setCreatedAt(DEFAULT_NOW);
        Booking saved = bookingRepository.save(booking);
        createdBookingIds.add(saved.getId());
        return saved;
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

    private static Instant vnTime(LocalDate date, int hour, int minute) {
        return date.atTime(hour, minute).atZone(VN_ZONE).toInstant();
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

    @Test
    void returnsSlotsAndPricesForTwoPitchesWhenNoBookings() throws Exception {
        User owner = createOwner();
        Venue venue = createVenue(owner, "Sân Test Hai Sân", 30, 60, 30);
        Pitch pitch5 = createPitch(venue, "Sân 5A", PitchType.FIVE, true);
        Pitch pitch7 = createPitch(venue, "Sân 7A", PitchType.SEVEN, true);

        LocalDate tomorrow = LocalDate.of(2026, 12, 29); // Thứ Ba (weekday = 2)
        addOpeningHour(venue, 2, "06:00", "24:00");
        addPriceRule(venue, PitchType.FIVE, List.of(2), "06:00", "17:00", 200_000, "Giờ thường");
        addPriceRule(venue, PitchType.FIVE, List.of(2), "17:00", "24:00", 400_000, "Giờ cao điểm");
        addPriceRule(venue, PitchType.SEVEN, List.of(2), "06:00", "24:00", 500_000, "Đồng giá");

        MvcResult result = mockMvc.perform(get("/api/public/venues/{slug}/availability", venue.getSlug())
                .param("date", tomorrow.toString())
                .param("durationMin", "90"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.venue.name").value("Sân Test Hai Sân"))
            .andExpect(jsonPath("$.venue.slug").value(venue.getSlug()))
            .andExpect(jsonPath("$.venue.timezone").value("Asia/Ho_Chi_Minh"))
            .andExpect(jsonPath("$.venue.slotStepMin").value(30))
            .andExpect(jsonPath("$.date").value("2026-12-29"))
            .andExpect(jsonPath("$.durationMin").value(90))
            .andExpect(jsonPath("$.pitches.length()").value(2))
            .andReturn();

        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        JsonNode p5 = root.get("pitches").get(0);
        JsonNode p7 = root.get("pitches").get(1);

        // 06:00 đến 22:30 bước 30 phút = 34 slot
        assertThat(p5.get("pitchId").asLong()).isEqualTo(pitch5.getId());
        assertThat(p5.get("name").asString()).isEqualTo("Sân 5A");
        assertThat(p5.get("type").asString()).isEqualTo("FIVE");
        assertThat(p5.get("slots").size()).isEqualTo(34);

        JsonNode firstSlot = p5.get("slots").get(0);
        assertThat(firstSlot.get("startTime").asString()).isEqualTo("06:00");
        assertThat(firstSlot.get("endTime").asString()).isEqualTo("07:30");
        assertThat(Instant.parse(firstSlot.get("startAt").asString())).isEqualTo(vnTime(tomorrow, 6, 0));
        assertThat(Instant.parse(firstSlot.get("endAt").asString())).isEqualTo(vnTime(tomorrow, 7, 30));
        assertThat(firstSlot.get("price").asInt()).isEqualTo(300_000); // 90p * 200k/h

        JsonNode lastSlot = p5.get("slots").get(33);
        assertThat(lastSlot.get("startTime").asString()).isEqualTo("22:30");
        assertThat(lastSlot.get("endTime").asString()).isEqualTo("24:00");
        assertThat(Instant.parse(lastSlot.get("startAt").asString())).isEqualTo(vnTime(tomorrow, 22, 30));
        assertThat(Instant.parse(lastSlot.get("endAt").asString())).isEqualTo(tomorrow.plusDays(1).atStartOfDay(VN_ZONE).toInstant());
        assertThat(lastSlot.get("price").asInt()).isEqualTo(600_000); // 90p * 400k/h

        assertThat(p7.get("pitchId").asLong()).isEqualTo(pitch7.getId());
        assertThat(p7.get("slots").size()).isEqualTo(34);
        assertThat(p7.get("slots").get(0).get("price").asInt()).isEqualTo(750_000); // 90p * 500k/h
    }

    @Test
    void blocksConfirmedBookingAndClosure_ignoresCancelledAndOtherVenueBookings() throws Exception {
        User owner = createOwner();
        Venue venue = createVenue(owner, "Sân Test Khoảng Bận", 30, 60, 30);
        Pitch pitch = createPitch(venue, "Sân 5A", PitchType.FIVE, true);

        Venue otherVenue = createVenue(owner, "Sân Khác", 30, 60, 30);
        Pitch otherPitch = createPitch(otherVenue, "Sân Khác 5A", PitchType.FIVE, true);

        LocalDate tomorrow = LocalDate.of(2026, 12, 29);
        addOpeningHour(venue, 2, "06:00", "24:00");
        addPriceRule(venue, PitchType.FIVE, List.of(2), "06:00", "24:00", 300_000, "Đồng giá");

        // Booking CONFIRMED 18:00-19:30 chặn 17:30, 18:00, 18:30, 19:00; giữ 17:00 và 19:30 (chạm sát)
        createBooking(venue, pitch, vnTime(tomorrow, 18, 0), vnTime(tomorrow, 19, 30),
            BookingStatus.CONFIRMED, "Anh Nam", "0901111111", "FC Nam");
        // Booking CANCELLED 10:00-11:30 không được chặn
        createBooking(venue, pitch, vnTime(tomorrow, 10, 0), vnTime(tomorrow, 11, 30),
            BookingStatus.CANCELLED, "Anh Huy", "0902222222", "FC Huy");
        // Closure 14:00-15:00 chặn 13:30, 14:00, 14:30 (với duration=60)
        createClosure(pitch, vnTime(tomorrow, 14, 0), vnTime(tomorrow, 15, 0), "Sửa đèn");
        // Booking CONFIRMED ở cụm khác lúc 20:00-21:00 không ảnh hưởng
        createBooking(otherVenue, otherPitch, vnTime(tomorrow, 20, 0), vnTime(tomorrow, 21, 0),
            BookingStatus.CONFIRMED, "Khách Cụm Khác", "0903333333", "FC Khác");

        MvcResult result = mockMvc.perform(get("/api/public/venues/{slug}/availability", venue.getSlug())
                .param("date", tomorrow.toString())
                .param("durationMin", "60"))
            .andExpect(status().isOk())
            .andReturn();

        JsonNode pitchNode = objectMapper.readTree(result.getResponse().getContentAsString())
            .get("pitches").get(0);
        List<String> times = startTimes(pitchNode);

        // Chạm sát booking CONFIRMED
        assertThat(times).contains("17:00", "19:30");
        assertThat(times).doesNotContain("17:30", "18:00", "18:30", "19:00");
        // CANCELLED không chặn
        assertThat(times).contains("09:30", "10:00", "10:30", "11:00");
        // Closure chặn
        assertThat(times).contains("13:00", "15:00");
        assertThat(times).doesNotContain("13:30", "14:00", "14:30");
        // Booking cụm khác không chặn
        assertThat(times).contains("20:00", "20:30");
    }

    @Test
    void excludesInactivePitch_filtersByPitchType_keepsFullyBookedPitchWithEmptySlots() throws Exception {
        User owner = createOwner();
        Venue venue = createVenue(owner, "Sân Test Lọc Sân", 30, 60, 30);
        Pitch activeFive = createPitch(venue, "Sân 5 Hoạt Động", PitchType.FIVE, true);
        Pitch fullSeven = createPitch(venue, "Sân 7 Đóng Kín", PitchType.SEVEN, true);
        createPitch(venue, "Sân 5 Đã Tắt", PitchType.FIVE, false);

        LocalDate tomorrow = LocalDate.of(2026, 12, 29);
        addOpeningHour(venue, 2, "06:00", "24:00");
        addPriceRule(venue, PitchType.FIVE, List.of(2), "06:00", "24:00", 300_000, "Thường");
        addPriceRule(venue, PitchType.SEVEN, List.of(2), "06:00", "24:00", 500_000, "Thường");

        // Đóng kín toàn bộ ngày cho sân 7
        createClosure(fullSeven, vnTime(tomorrow, 6, 0), tomorrow.plusDays(1).atStartOfDay(VN_ZONE).toInstant(), "Bảo trì");

        // Không lọc pitchType: không có sân active=false; sân 7 vẫn có mặt với slots rỗng
        MvcResult allRes = mockMvc.perform(get("/api/public/venues/{slug}/availability", venue.getSlug())
                .param("date", tomorrow.toString())
                .param("durationMin", "60"))
            .andExpect(status().isOk())
            .andReturn();

        JsonNode allPitches = objectMapper.readTree(allRes.getResponse().getContentAsString()).get("pitches");
        assertThat(allPitches.size()).isEqualTo(2);
        assertThat(allPitches.get(0).get("pitchId").asLong()).isEqualTo(activeFive.getId());
        assertThat(allPitches.get(0).get("slots").size()).isGreaterThan(0);
        assertThat(allPitches.get(1).get("pitchId").asLong()).isEqualTo(fullSeven.getId());
        assertThat(allPitches.get(1).get("slots").size()).isEqualTo(0);

        // Lọc theo pitchType=SEVEN: chỉ trả sân 7 (slots rỗng)
        mockMvc.perform(get("/api/public/venues/{slug}/availability", venue.getSlug())
                .param("date", tomorrow.toString())
                .param("durationMin", "60")
                .param("pitchType", "SEVEN"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.pitches.length()").value(1))
            .andExpect(jsonPath("$.pitches[0].pitchId").value(fullSeven.getId()))
            .andExpect(jsonPath("$.pitches[0].slots.length()").value(0));
    }

    @Test
    void closedDayReturnsEmptySlots_unpricedSlotsExcluded_multiSegmentPeakPriceSummed() throws Exception {
        User owner = createOwner();
        Venue venue = createVenue(owner, "Sân Test Nghỉ Và Giá", 30, 60, 30);
        createPitch(venue, "Sân 5A", PitchType.FIVE, true);

        LocalDate tuesday = LocalDate.of(2026, 12, 29); // weekday = 2 (mở nhưng thiếu giá ngoài 15:00-20:00)
        LocalDate wednesday = LocalDate.of(2026, 12, 30); // weekday = 3 (nghỉ cả ngày)
        addOpeningHour(venue, 2, "06:00", "24:00");
        addPriceRule(venue, PitchType.FIVE, List.of(2), "15:00", "17:00", 300_000, "Chiều");
        addPriceRule(venue, PitchType.FIVE, List.of(2), "17:00", "20:00", 500_000, "Cao điểm");

        // Ngày nghỉ (Thứ Tư không có OpeningHour) -> sân active vẫn liệt kê với slots rỗng
        mockMvc.perform(get("/api/public/venues/{slug}/availability", venue.getSlug())
                .param("date", wednesday.toString())
                .param("durationMin", "90"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.pitches.length()").value(1))
            .andExpect(jsonPath("$.pitches[0].slots.length()").value(0));

        // Ngày mở nhưng chỉ phủ giá 15:00-20:00: slot 90 phút hợp lệ từ 15:00 đến 18:30 (8 slot)
        MvcResult openRes = mockMvc.perform(get("/api/public/venues/{slug}/availability", venue.getSlug())
                .param("date", tuesday.toString())
                .param("durationMin", "90"))
            .andExpect(status().isOk())
            .andReturn();

        JsonNode pitchNode = objectMapper.readTree(openRes.getResponse().getContentAsString())
            .get("pitches").get(0);
        List<String> times = startTimes(pitchNode);
        assertThat(times).containsExactly(
            "15:00", "15:30", "16:00", "16:30", "17:00", "17:30", "18:00", "18:30"
        );

        // 16:30-18:00: 30p * 300.000/h (150.000) + 60p * 500.000/h (500.000) = 650.000
        JsonNode crossingSlot = findSlot(pitchNode, "16:30");
        assertThat(crossingSlot).isNotNull();
        assertThat(crossingSlot.get("endTime").asString()).isEqualTo("18:00");
        assertThat(crossingSlot.get("price").asInt()).isEqualTo(650_000);
    }

    @Test
    void minNoticeFiltersSlotsBeforeNowPlusMinNotice() throws Exception {
        User owner = createOwner();
        Venue venue = createVenue(owner, "Sân Test Min Notice", 30, 60, 30);
        createPitch(venue, "Sân 5A", PitchType.FIVE, true);

        LocalDate today = LocalDate.of(2026, 12, 28); // Thứ Hai (weekday = 1)
        addOpeningHour(venue, 1, "06:00", "24:00");
        addPriceRule(venue, PitchType.FIVE, List.of(1), "06:00", "24:00", 300_000, "Đồng giá");

        // Mốc 17:10 VN + minNotice 60p = 18:10 VN -> 17:30 và 18:00 đều bị loại, 18:30 hợp lệ
        testClock.setFixed(vnTime(today, 17, 10));
        MvcResult res1710 = mockMvc.perform(get("/api/public/venues/{slug}/availability", venue.getSlug())
                .param("date", today.toString())
                .param("durationMin", "60"))
            .andExpect(status().isOk())
            .andReturn();
        List<String> times1710 = startTimes(
            objectMapper.readTree(res1710.getResponse().getContentAsString()).get("pitches").get(0)
        );
        assertThat(times1710).doesNotContain("17:30", "18:00");
        assertThat(times1710).contains("18:30");

        // Mốc 17:00 VN + minNotice 60p = 18:00 VN -> 17:30 bị loại, 18:00 hợp lệ
        testClock.setFixed(vnTime(today, 17, 0));
        MvcResult res1700 = mockMvc.perform(get("/api/public/venues/{slug}/availability", venue.getSlug())
                .param("date", today.toString())
                .param("durationMin", "60"))
            .andExpect(status().isOk())
            .andReturn();
        List<String> times1700 = startTimes(
            objectMapper.readTree(res1700.getResponse().getContentAsString()).get("pitches").get(0)
        );
        assertThat(times1700).doesNotContain("17:30");
        assertThat(times1700).contains("18:00");
    }

    @Test
    void validationErrorsReturn400WithFieldErrors_andUnknownSlugReturns404() throws Exception {
        User owner = createOwner();
        Venue venue = createVenue(owner, "Sân Bước 60", 60, 60, 14);
        createPitch(venue, "Sân 5A", PitchType.FIVE, true);
        addOpeningHour(venue, 2, "06:00", "24:00");
        addPriceRule(venue, PitchType.FIVE, List.of(2), "06:00", "24:00", 300_000, "Đồng giá");

        LocalDate today = LocalDate.of(2026, 12, 28);
        LocalDate tomorrow = today.plusDays(1);

        // date sai định dạng
        mockMvc.perform(get("/api/public/venues/{slug}/availability", venue.getSlug())
                .param("date", "2026-99-99")
                .param("durationMin", "60"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.date").exists());

        // date ở quá khứ
        mockMvc.perform(get("/api/public/venues/{slug}/availability", venue.getSlug())
                .param("date", today.minusDays(1).toString())
                .param("durationMin", "60"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.date").exists());

        // date vượt maxAdvanceDays (14)
        mockMvc.perform(get("/api/public/venues/{slug}/availability", venue.getSlug())
                .param("date", today.plusDays(15).toString())
                .param("durationMin", "60"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.date").exists());

        // durationMin ngoài {60, 90, 120}
        mockMvc.perform(get("/api/public/venues/{slug}/availability", venue.getSlug())
                .param("date", tomorrow.toString())
                .param("durationMin", "45"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.durationMin").exists());

        mockMvc.perform(get("/api/public/venues/{slug}/availability", venue.getSlug())
                .param("date", tomorrow.toString())
                .param("durationMin", "150"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.durationMin").exists());

        // slotStepMin = 60 -> durationMin = 90 không chia hết cho 60 -> 400; 60 & 120 -> 200
        mockMvc.perform(get("/api/public/venues/{slug}/availability", venue.getSlug())
                .param("date", tomorrow.toString())
                .param("durationMin", "90"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.durationMin").exists());

        mockMvc.perform(get("/api/public/venues/{slug}/availability", venue.getSlug())
                .param("date", tomorrow.toString())
                .param("durationMin", "60"))
            .andExpect(status().isOk());

        mockMvc.perform(get("/api/public/venues/{slug}/availability", venue.getSlug())
                .param("date", tomorrow.toString())
                .param("durationMin", "120"))
            .andExpect(status().isOk());

        // pitchType không hợp lệ
        mockMvc.perform(get("/api/public/venues/{slug}/availability", venue.getSlug())
                .param("date", tomorrow.toString())
                .param("durationMin", "60")
                .param("pitchType", "INVALID"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.pitchType").exists());

        // slug không tồn tại -> 404
        mockMvc.perform(get("/api/public/venues/{slug}/availability", "khong-ton-tai-" + uniqueSuffix())
                .param("date", tomorrow.toString())
                .param("durationMin", "60"))
            .andExpect(status().isNotFound());
    }

    @Test
    void responseDoesNotLeakOwnerOrCustomerOrBookingOrClosureDetails() throws Exception {
        User owner = createOwner();
        Venue venue = createVenue(owner, "Sân Test Bảo Mật", 30, 60, 30);
        Pitch pitch = createPitch(venue, "Sân 5A", PitchType.FIVE, true);

        LocalDate tomorrow = LocalDate.of(2026, 12, 29);
        addOpeningHour(venue, 2, "06:00", "24:00");
        addPriceRule(venue, PitchType.FIVE, List.of(2), "06:00", "24:00", 300_000, "Đồng giá");

        Booking booking = createBooking(
            venue,
            pitch,
            vnTime(tomorrow, 18, 0),
            vnTime(tomorrow, 19, 0),
            BookingStatus.CONFIRMED,
            "Khách Bí Mật Audit",
            "0987654321",
            "Đội Bóng Bí Mật"
        );
        createClosure(pitch, vnTime(tomorrow, 12, 0), vnTime(tomorrow, 13, 0), "Bảo trì bí mật nội bộ");

        MvcResult result = mockMvc.perform(get("/api/public/venues/{slug}/availability", venue.getSlug())
                .param("date", tomorrow.toString())
                .param("durationMin", "60"))
            .andExpect(status().isOk())
            .andReturn();

        String rawBody = result.getResponse().getContentAsString();
        assertThat(rawBody)
            .doesNotContain("ownerId")
            .doesNotContain("bookingId")
            .doesNotContain("cancelToken")
            .doesNotContain("customerName")
            .doesNotContain("teamName")
            .doesNotContain("phone")
            .doesNotContain("reason")
            .doesNotContain("Khách Bí Mật Audit")
            .doesNotContain("0987654321")
            .doesNotContain("Đội Bóng Bí Mật")
            .doesNotContain(booking.getCancelToken())
            .doesNotContain("Bảo trì bí mật nội bộ");

        // Kiểm tra chính xác tập khóa của mỗi phần tử slot
        JsonNode root = objectMapper.readTree(rawBody);
        JsonNode firstSlot = root.get("pitches").get(0).get("slots").get(0);
        Set<String> slotKeys = new HashSet<>(firstSlot.propertyNames());
        assertThat(slotKeys).containsExactlyInAnyOrder("startTime", "endTime", "startAt", "endAt", "price");
    }

    @Test
    void localTodayComputedInVenueTimezoneNearUtcMidnight() throws Exception {
        User owner = createOwner();
        Venue venue = createVenue(owner, "Sân Test Nửa Đêm UTC", 30, 60, 30);
        createPitch(venue, "Sân 5A", PitchType.FIVE, true);

        // 2026-12-24 là Thứ Năm (weekday = 4)
        addOpeningHour(venue, 4, "06:00", "24:00");
        addPriceRule(venue, PitchType.FIVE, List.of(4), "06:00", "24:00", 300_000, "Đồng giá");

        // 2026-12-23T17:30:00Z == 2026-12-24 00:30 giờ Asia/Ho_Chi_Minh
        testClock.setFixed(Instant.parse("2026-12-23T17:30:00Z"));

        mockMvc.perform(get("/api/public/venues/{slug}/availability", venue.getSlug())
                .param("date", "2026-12-23")
                .param("durationMin", "60"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.date").exists());

        MvcResult okRes = mockMvc.perform(get("/api/public/venues/{slug}/availability", venue.getSlug())
                .param("date", "2026-12-24")
                .param("durationMin", "60"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.date").value("2026-12-24"))
            .andReturn();
        JsonNode okRoot = objectMapper.readTree(okRes.getResponse().getContentAsString());
        assertThat(okRoot.get("pitches").get(0).get("slots").size()).isGreaterThan(0);
    }
}
