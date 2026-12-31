package com.example.minifootballbookingsystem.pitch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.minifootballbookingsystem.TestcontainersConfiguration;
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
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class OwnerOpeningHoursAndClosuresIntegrationTest {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private Clock clock;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private VenueRepository venueRepository;

    @Autowired
    private PitchRepository pitchRepository;

    @Autowired
    private OpeningHourRepository openingHourRepository;

    @Autowired
    private PriceRuleRepository priceRuleRepository;

    @Autowired
    private ClosureRepository closureRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private record Fixture(String token, long venueId, String slug) {
    }

    private String futureVnOffsetIso(int plusDays, int hour, int minute) {
        return LocalDate.now(clock.withZone(VN_ZONE))
            .plusDays(plusDays)
            .atTime(hour, minute, 0)
            .atZone(VN_ZONE)
            .toOffsetDateTime()
            .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
    }

    private Fixture createOwnerAndVenue(String email, String slug) throws Exception {
        MvcResult reg = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"%s","password":"password123","phone":"0901 234 567"}
                    """.formatted(email)))
            .andExpect(status().isCreated())
            .andReturn();
        String token = objectMapper.readTree(reg.getResponse().getContentAsString()).get("accessToken").asText();

        long venueId = createVenueForToken(token, "Cụm " + slug, slug);
        return new Fixture(token, venueId, slug);
    }

    private long createVenueForToken(String token, String name, String slug) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/owner/venues")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"%s","slug":"%s","address":"20 Láng Hạ","phone":"0901234567","slotStepMin":30}
                    """.formatted(name, slug)))
            .andExpect(status().isCreated())
            .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }

    private long createPitchApi(String token, long venueId, String name) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/owner/venues/{venueId}/pitches", venueId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"%s","type":"FIVE"}
                    """.formatted(name)))
            .andExpect(status().isCreated())
            .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }

    private Booking insertBooking(long venueId, long pitchId, Instant startAt, Instant endAt, BookingStatus status) {
        Booking b = new Booking();
        b.setVenue(venueRepository.getReferenceById(venueId));
        b.setPitch(pitchRepository.getReferenceById(pitchId));
        b.setCustomerName("Khách Bảo Trì");
        b.setPhone("0908111222");
        b.setTeamName("FC Bảo Trì");
        b.setStartAt(startAt);
        b.setEndAt(endAt);
        b.setPrice(400000);
        b.setStatus(status);
        b.setSource(BookingSource.ONLINE);
        b.setCancelToken("t09-" + UUID.randomUUID());
        b.setSeenByOwner(false);
        return bookingRepository.saveAndFlush(b);
    }

    @Test
    void timeOfDay2400RoundTripsLosslesslyOnRealPostgres() throws Exception {
        Fixture fixture = createOwnerAndVenue("t09-roundtrip@sanbong.vn", "t09-roundtrip");
        Venue venue = venueRepository.findById(fixture.venueId()).orElseThrow();

        // 1. OpeningHour round-trip 00:00 -> 24:00
        OpeningHour oh = new OpeningHour();
        oh.setVenue(venue);
        oh.setWeekday((short) 1);
        oh.setOpenTime(TimeOfDay.MIDNIGHT);
        oh.setCloseTime(TimeOfDay.END_OF_DAY);
        OpeningHour savedOh = openingHourRepository.saveAndFlush(oh);

        String rawOhClose = jdbcTemplate.queryForObject(
            "SELECT close_time::text FROM opening_hours WHERE id = ?",
            String.class,
            savedOh.getId()
        );
        assertThat(rawOhClose).isEqualTo("24:00:00");

        OpeningHour reloadedOh = openingHourRepository.findById(savedOh.getId()).orElseThrow();
        assertThat(reloadedOh.getOpenTime()).isEqualTo(TimeOfDay.MIDNIGHT);
        assertThat(reloadedOh.getCloseTime()).isEqualTo(TimeOfDay.END_OF_DAY);
        assertThat(reloadedOh.getCloseTime().toString()).isEqualTo("24:00");

        // 2. PriceRule round-trip 22:00 -> 24:00
        PriceRule rule = new PriceRule();
        rule.setVenue(venue);
        rule.setPitchType(PitchType.FIVE);
        rule.setWeekdays(List.of((short) 1, (short) 2));
        rule.setStartTime(TimeOfDay.of(22, 0));
        rule.setEndTime(TimeOfDay.END_OF_DAY);
        rule.setPricePerHour(350000);
        rule.setLabel("Đêm muộn");
        PriceRule savedRule = priceRuleRepository.saveAndFlush(rule);

        String rawRuleEnd = jdbcTemplate.queryForObject(
            "SELECT end_time::text FROM price_rules WHERE id = ?",
            String.class,
            savedRule.getId()
        );
        assertThat(rawRuleEnd).isEqualTo("24:00:00");

        PriceRule reloadedRule = priceRuleRepository.findById(savedRule.getId()).orElseThrow();
        assertThat(reloadedRule.getEndTime()).isEqualTo(TimeOfDay.END_OF_DAY);
        assertThat(reloadedRule.getEndTime().toString()).isEqualTo("24:00");
    }

    @Test
    void getOpeningHoursAlwaysReturns7DaysWithClosedDefaults() throws Exception {
        Fixture fixture = createOwnerAndVenue("t09-get7@sanbong.vn", "t09-get7");

        mockMvc.perform(get("/api/owner/venues/{venueId}/opening-hours", fixture.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + fixture.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(7))
            .andExpect(jsonPath("$[0].weekday").value(1))
            .andExpect(jsonPath("$[0].closed").value(true))
            .andExpect(jsonPath("$[0].openTime").isEmpty())
            .andExpect(jsonPath("$[0].closeTime").isEmpty())
            .andExpect(jsonPath("$[6].weekday").value(7))
            .andExpect(jsonPath("$[6].closed").value(true));
    }

    @Test
    void putOpeningHoursReplacesAllAndPreserves2400AndClosedDays() throws Exception {
        Fixture fixture = createOwnerAndVenue("t09-put@sanbong.vn", "t09-put");

        String body = """
            [
              {"weekday":1,"closed":false,"openTime":"06:00","closeTime":"24:00"},
              {"weekday":2,"closed":false,"openTime":"06:00","closeTime":"23:30"},
              {"weekday":3,"closed":false,"openTime":"06:30","closeTime":"22:00"},
              {"weekday":4,"closed":false,"openTime":"07:00","closeTime":"24:00"},
              {"weekday":5,"closed":false,"openTime":"06:00","closeTime":"24:00"},
              {"weekday":6,"closed":false,"openTime":"05:30","closeTime":"24:00"},
              {"weekday":7,"closed":true,"openTime":null,"closeTime":null}
            ]
            """;

        mockMvc.perform(put("/api/owner/venues/{venueId}/opening-hours", fixture.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + fixture.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(7))
            .andExpect(jsonPath("$[0].openTime").value("06:00"))
            .andExpect(jsonPath("$[0].closeTime").value("24:00"))
            .andExpect(jsonPath("$[6].closed").value(true));

        // Verify GET reads back accurately from DB (and Sunday has no row in DB)
        assertThat(openingHourRepository.findByVenueIdOrderByWeekdayAsc(fixture.venueId())).hasSize(6);

        mockMvc.perform(get("/api/owner/venues/{venueId}/opening-hours", fixture.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + fixture.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].openTime").value("06:00"))
            .andExpect(jsonPath("$[0].closeTime").value("24:00"))
            .andExpect(jsonPath("$[5].openTime").value("05:30"))
            .andExpect(jsonPath("$[5].closeTime").value("24:00"))
            .andExpect(jsonPath("$[6].closed").value(true))
            .andExpect(jsonPath("$[6].openTime").isEmpty());

        // Replace again to verify atomic replacement doesn't hit unique constraint
        String secondBody = """
            [
              {"weekday":1,"closed":true,"openTime":null,"closeTime":null},
              {"weekday":2,"closed":false,"openTime":"08:00","closeTime":"21:00"},
              {"weekday":3,"closed":false,"openTime":"08:00","closeTime":"21:00"},
              {"weekday":4,"closed":false,"openTime":"08:00","closeTime":"21:00"},
              {"weekday":5,"closed":false,"openTime":"08:00","closeTime":"21:00"},
              {"weekday":6,"closed":false,"openTime":"07:00","closeTime":"24:00"},
              {"weekday":7,"closed":false,"openTime":"07:00","closeTime":"24:00"}
            ]
            """;

        mockMvc.perform(put("/api/owner/venues/{venueId}/opening-hours", fixture.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + fixture.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(secondBody))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].closed").value(true))
            .andExpect(jsonPath("$[6].closed").value(false))
            .andExpect(jsonPath("$[6].closeTime").value("24:00"));
    }

    @Test
    void putOpeningHoursRejectsMissingDuplicateInvalidOrderAndMisalignedSlotStepWith400() throws Exception {
        Fixture fixture = createOwnerAndVenue("t09-val@sanbong.vn", "t09-val");

        // Missing weekday 7 (only 6 items)
        mockMvc.perform(put("/api/owner/venues/{venueId}/opening-hours", fixture.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + fixture.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    [
                      {"weekday":1,"closed":false,"openTime":"06:00","closeTime":"22:00"},
                      {"weekday":2,"closed":false,"openTime":"06:00","closeTime":"22:00"},
                      {"weekday":3,"closed":false,"openTime":"06:00","closeTime":"22:00"},
                      {"weekday":4,"closed":false,"openTime":"06:00","closeTime":"22:00"},
                      {"weekday":5,"closed":false,"openTime":"06:00","closeTime":"22:00"},
                      {"weekday":6,"closed":false,"openTime":"06:00","closeTime":"22:00"}
                    ]
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.errors['weekday.7']").isNotEmpty());

        // Duplicate weekday 1 (and missing 7)
        mockMvc.perform(put("/api/owner/venues/{venueId}/opening-hours", fixture.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + fixture.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    [
                      {"weekday":1,"closed":false,"openTime":"06:00","closeTime":"22:00"},
                      {"weekday":1,"closed":false,"openTime":"07:00","closeTime":"22:00"},
                      {"weekday":2,"closed":false,"openTime":"06:00","closeTime":"22:00"},
                      {"weekday":3,"closed":false,"openTime":"06:00","closeTime":"22:00"},
                      {"weekday":4,"closed":false,"openTime":"06:00","closeTime":"22:00"},
                      {"weekday":5,"closed":false,"openTime":"06:00","closeTime":"22:00"},
                      {"weekday":6,"closed":false,"openTime":"06:00","closeTime":"22:00"}
                    ]
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors['weekday.1']").isNotEmpty())
            .andExpect(jsonPath("$.errors['weekday.7']").isNotEmpty());

        // Combined errors: weekday 1 open>=close, weekday 2 misaligned slot step (06:15 on 30-min venue), weekday 3 openTime=24:00
        mockMvc.perform(put("/api/owner/venues/{venueId}/opening-hours", fixture.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + fixture.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    [
                      {"weekday":1,"closed":false,"openTime":"18:00","closeTime":"18:00"},
                      {"weekday":2,"closed":false,"openTime":"06:15","closeTime":"22:00"},
                      {"weekday":3,"closed":false,"openTime":"24:00","closeTime":"24:00"},
                      {"weekday":4,"closed":false,"openTime":"06:00","closeTime":"22:00"},
                      {"weekday":5,"closed":false,"openTime":"06:00","closeTime":"22:00"},
                      {"weekday":6,"closed":false,"openTime":"06:00","closeTime":"22:00"},
                      {"weekday":7,"closed":true,"openTime":null,"closeTime":null}
                    ]
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors['weekday.1.closeTime']").isNotEmpty())
            .andExpect(jsonPath("$.errors['weekday.2.openTime']").isNotEmpty())
            .andExpect(jsonPath("$.errors['weekday.3.openTime']").isNotEmpty());
    }

    @Test
    void createClosuresForMultiplePitchesAndListWithIncludePastFilter() throws Exception {
        Fixture fixture = createOwnerAndVenue("t09-closures@sanbong.vn", "t09-closures");
        long pitch1 = createPitchApi(fixture.token(), fixture.venueId(), "Sân 5A");
        long pitch2 = createPitchApi(fixture.token(), fixture.venueId(), "Sân 5B");

        // Insert a past closure directly in DB to verify includePast=false vs includePast=true
        Instant now = Instant.now(clock);
        Closure past = new Closure();
        past.setPitch(pitchRepository.getReferenceById(pitch1));
        past.setStartAt(now.minus(5, ChronoUnit.DAYS));
        past.setEndAt(now.minus(4, ChronoUnit.DAYS));
        past.setReason("Bảo trì cũ");
        closureRepository.saveAndFlush(past);

        // Create closure for 2 pitches using ISO-8601 with +07:00 offset
        mockMvc.perform(post("/api/owner/venues/{venueId}/closures", fixture.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + fixture.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "pitchIds": [%d, %d],
                      "startAt": "%s",
                      "endAt": "%s",
                      "reason": "  Bảo dưỡng cỏ nhân tạo  "
                    }
                    """.formatted(
                        pitch1,
                        pitch2,
                        futureVnOffsetIso(10, 8, 0),
                        futureVnOffsetIso(10, 12, 0)
                    )))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.closures.length()").value(2))
            .andExpect(jsonPath("$.closures[0].pitchName").value("Sân 5A"))
            .andExpect(jsonPath("$.closures[0].reason").value("Bảo dưỡng cỏ nhân tạo"))
            .andExpect(jsonPath("$.closures[1].pitchName").value("Sân 5B"))
            .andExpect(jsonPath("$.totalConflictingBookings").value(0));

        // Overlapping closure on same pitch is allowed
        mockMvc.perform(post("/api/owner/venues/{venueId}/closures", fixture.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + fixture.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "pitchIds": [%d],
                      "startAt": "%s",
                      "endAt": "%s",
                      "reason": "Kiểm tra đèn"
                    }
                    """.formatted(
                        pitch1,
                        futureVnOffsetIso(10, 10, 0),
                        futureVnOffsetIso(10, 14, 0)
                    )))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.closures.length()").value(1));

        // Default GET excludes past closures -> 3 active closures sorted by startAt
        mockMvc.perform(get("/api/owner/venues/{venueId}/closures", fixture.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + fixture.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(3));

        // includePast=true returns all 4 closures (oldest first)
        mockMvc.perform(get("/api/owner/venues/{venueId}/closures", fixture.venueId())
                .param("includePast", "true")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + fixture.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(4))
            .andExpect(jsonPath("$[0].reason").value("Bảo trì cũ"));
    }

    @Test
    void createClosureWithPitchFromAnotherVenueReturns404() throws Exception {
        Fixture owner = createOwnerAndVenue("t09-cross@sanbong.vn", "t09-cross-a");
        long venueBId = createVenueForToken(owner.token(), "Cụm Khác", "t09-cross-b");
        long pitchA = createPitchApi(owner.token(), owner.venueId(), "Sân A");
        long pitchB = createPitchApi(owner.token(), venueBId, "Sân B");

        mockMvc.perform(post("/api/owner/venues/{venueId}/closures", owner.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "pitchIds": [%d, %d],
                      "startAt": "%s",
                      "endAt": "%s",
                      "reason": "Đóng nhầm sân cụm khác"
                    }
                    """.formatted(
                        pitchA,
                        pitchB,
                        futureVnOffsetIso(15, 8, 0),
                        futureVnOffsetIso(15, 12, 0)
                    )))
            .andExpect(status().isNotFound())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(404));

        // Ensure atomic rollback: no closure created even for valid pitchA
        assertThat(closureRepository.findAllByVenueId(owner.venueId())).isEmpty();
    }

    @Test
    void createClosureRejectsInvalidTimeRangesWith400() throws Exception {
        Fixture fixture = createOwnerAndVenue("t09-cl-val@sanbong.vn", "t09-cl-val");
        long pitchId = createPitchApi(fixture.token(), fixture.venueId(), "Sân Validate");

        Instant now = Instant.now(clock);
        Instant future = now.plus(5, ChronoUnit.DAYS).truncatedTo(ChronoUnit.HOURS);

        // endAt <= startAt -> 400
        mockMvc.perform(post("/api/owner/venues/{venueId}/closures", fixture.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + fixture.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"pitchIds":[%d],"startAt":"%s","endAt":"%s"}
                    """.formatted(pitchId, future, future)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.endAt").isNotEmpty());

        // endAt in the past -> 400
        Instant pastStart = now.minus(5, ChronoUnit.HOURS).truncatedTo(ChronoUnit.HOURS);
        Instant pastEnd = now.minus(2, ChronoUnit.HOURS).truncatedTo(ChronoUnit.HOURS);
        mockMvc.perform(post("/api/owner/venues/{venueId}/closures", fixture.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + fixture.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"pitchIds":[%d],"startAt":"%s","endAt":"%s"}
                    """.formatted(pitchId, pastStart, pastEnd)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.endAt").isNotEmpty());

        // Duration > 365 days -> 400
        Instant over365End = future.plus(366, ChronoUnit.DAYS);
        mockMvc.perform(post("/api/owner/venues/{venueId}/closures", fixture.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + fixture.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"pitchIds":[%d],"startAt":"%s","endAt":"%s"}
                    """.formatted(pitchId, future, over365End)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.endAt").isNotEmpty());
    }

    @Test
    void createClosureCountsConflictingConfirmedBookingsWithoutCancellingThem() throws Exception {
        Fixture fixture = createOwnerAndVenue("t09-conflict@sanbong.vn", "t09-conflict");
        long pitch1 = createPitchApi(fixture.token(), fixture.venueId(), "Sân 5A");
        long pitch2 = createPitchApi(fixture.token(), fixture.venueId(), "Sân 5B");

        Instant base = Instant.now(clock).plus(10, ChronoUnit.DAYS).truncatedTo(ChronoUnit.HOURS);
        // Pitch 1: 2 overlapping CONFIRMED, 1 overlapping CANCELLED (ignored), 1 adjacent non-overlapping (ignored)
        Booking b1 = insertBooking(fixture.venueId(), pitch1, base.plus(1, ChronoUnit.HOURS), base.plus(2, ChronoUnit.HOURS), BookingStatus.CONFIRMED);
        Booking b2 = insertBooking(fixture.venueId(), pitch1, base.plus(3, ChronoUnit.HOURS), base.plus(5, ChronoUnit.HOURS), BookingStatus.CONFIRMED);
        insertBooking(fixture.venueId(), pitch1, base.plus(1, ChronoUnit.HOURS), base.plus(2, ChronoUnit.HOURS), BookingStatus.CANCELLED);
        insertBooking(fixture.venueId(), pitch1, base.plus(4, ChronoUnit.HOURS), base.plus(5, ChronoUnit.HOURS), BookingStatus.CANCELLED);
        // Adjacent ending right at closure start -> does NOT overlap
        insertBooking(fixture.venueId(), pitch1, base.minus(1, ChronoUnit.HOURS), base, BookingStatus.CONFIRMED);

        // Pitch 2: 0 overlapping bookings

        mockMvc.perform(post("/api/owner/venues/{venueId}/closures", fixture.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + fixture.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "pitchIds": [%d, %d],
                      "startAt": "%s",
                      "endAt": "%s",
                      "reason": "Sửa lưới"
                    }
                    """.formatted(pitch1, pitch2, base, base.plus(4, ChronoUnit.HOURS))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.totalConflictingBookings").value(2))
            .andExpect(jsonPath("$.conflictingBookings[0].pitchId").value(pitch1))
            .andExpect(jsonPath("$.conflictingBookings[0].count").value(2))
            .andExpect(jsonPath("$.conflictingBookings[1].pitchId").value(pitch2))
            .andExpect(jsonPath("$.conflictingBookings[1].count").value(0));

        // Verify conflicting bookings remain CONFIRMED
        assertThat(bookingRepository.findById(b1.getId()).orElseThrow().getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(bookingRepository.findById(b2.getId()).orElseThrow().getStatus()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void deleteClosureReturns204AndRejectsCrossVenueClosureWith404() throws Exception {
        Fixture owner = createOwnerAndVenue("t09-del@sanbong.vn", "t09-del-a");
        long venueBId = createVenueForToken(owner.token(), "Cụm B", "t09-del-b");
        long pitchA = createPitchApi(owner.token(), owner.venueId(), "Sân A");
        long pitchB = createPitchApi(owner.token(), venueBId, "Sân B");

        MvcResult createdB = mockMvc.perform(post("/api/owner/venues/{venueId}/closures", venueBId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"pitchIds":[%d],"startAt":"%s","endAt":"%s","reason":"B"}
                    """.formatted(pitchB, futureVnOffsetIso(20, 8, 0), futureVnOffsetIso(20, 10, 0))))
            .andExpect(status().isCreated())
            .andReturn();
        long closureBId = objectMapper.readTree(createdB.getResponse().getContentAsString())
            .get("closures").get(0).get("id").asLong();

        // Trying to delete venue B's closure using venue A's URL -> 404
        mockMvc.perform(delete("/api/owner/venues/{venueId}/closures/{closureId}", owner.venueId(), closureBId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
            .andExpect(status().isNotFound());

        // Create and delete closure on venue A -> 204
        MvcResult createdA = mockMvc.perform(post("/api/owner/venues/{venueId}/closures", owner.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"pitchIds":[%d],"startAt":"%s","endAt":"%s","reason":"A"}
                    """.formatted(pitchA, futureVnOffsetIso(21, 8, 0), futureVnOffsetIso(21, 10, 0))))
            .andExpect(status().isCreated())
            .andReturn();
        long closureAId = objectMapper.readTree(createdA.getResponse().getContentAsString())
            .get("closures").get(0).get("id").asLong();

        mockMvc.perform(delete("/api/owner/venues/{venueId}/closures/{closureId}", owner.venueId(), closureAId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
            .andExpect(status().isNoContent());

        assertThat(closureRepository.findById(closureAId)).isEmpty();
    }

    @Test
    void openingHoursAndClosuresEnforceOwnership403AndAuth401() throws Exception {
        Fixture ownerA = createOwnerAndVenue("t09-sec-a@sanbong.vn", "t09-sec-a");
        Fixture ownerB = createOwnerAndVenue("t09-sec-b@sanbong.vn", "t09-sec-b");
        long pitchB = createPitchApi(ownerB.token(), ownerB.venueId(), "Sân B");

        MvcResult createdB = mockMvc.perform(post("/api/owner/venues/{venueId}/closures", ownerB.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerB.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"pitchIds":[%d],"startAt":"%s","endAt":"%s"}
                    """.formatted(pitchB, futureVnOffsetIso(25, 8, 0), futureVnOffsetIso(25, 10, 0))))
            .andExpect(status().isCreated())
            .andReturn();
        long closureBId = objectMapper.readTree(createdB.getResponse().getContentAsString())
            .get("closures").get(0).get("id").asLong();

        // Owner A accessing Owner B -> 403
        mockMvc.perform(get("/api/owner/venues/{venueId}/opening-hours", ownerB.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token()))
            .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/owner/venues/{venueId}/opening-hours", ownerB.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("[]"))
            .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/owner/venues/{venueId}/closures", ownerB.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token()))
            .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/owner/venues/{venueId}/closures", ownerB.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"pitchIds":[%d],"startAt":"%s","endAt":"%s"}
                    """.formatted(pitchB, futureVnOffsetIso(26, 8, 0), futureVnOffsetIso(26, 10, 0))))
            .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/owner/venues/{venueId}/closures/{closureId}", ownerB.venueId(), closureBId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token()))
            .andExpect(status().isForbidden());

        // Unauthenticated -> 401
        mockMvc.perform(get("/api/owner/venues/1/opening-hours")).andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/owner/venues/1/opening-hours")
                .contentType(MediaType.APPLICATION_JSON)
                .content("[]"))
            .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/owner/venues/1/closures")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/owner/venues/1/closures")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"pitchIds":[1],"startAt":"%s","endAt":"%s"}
                    """.formatted(futureVnOffsetIso(26, 8, 0), futureVnOffsetIso(26, 10, 0))))
            .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/owner/venues/1/closures/1")).andExpect(status().isUnauthorized());
    }
}
