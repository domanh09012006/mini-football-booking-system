package com.example.minifootballbookingsystem.pitch;

import static org.assertj.core.api.Assertions.assertThat;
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
import com.example.minifootballbookingsystem.pitch.entity.Pitch;
import com.example.minifootballbookingsystem.pitch.entity.PitchType;
import com.example.minifootballbookingsystem.pitch.repository.PitchRepository;
import com.example.minifootballbookingsystem.venue.entity.Venue;
import com.example.minifootballbookingsystem.venue.repository.VenueRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class OwnerPitchIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private VenueRepository venueRepository;

    @Autowired
    private PitchRepository pitchRepository;

    @Autowired
    private BookingRepository bookingRepository;

    private record OwnerVenueFixture(String token, long venueId, String slug) {
    }

    private OwnerVenueFixture createOwnerAndVenue(String email, String slug) throws Exception {
        MvcResult reg = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"%s","password":"password123","phone":"0901 234 567"}
                    """.formatted(email)))
            .andExpect(status().isCreated())
            .andReturn();
        String token = objectMapper.readTree(reg.getResponse().getContentAsString()).get("accessToken").asText();

        long venueId = createVenueForToken(token, "Cụm " + slug, slug);
        return new OwnerVenueFixture(token, venueId, slug);
    }

    private long createVenueForToken(String token, String name, String slug) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/owner/venues")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"%s","slug":"%s","address":"10 Nguyễn Trãi","phone":"0901234567"}
                    """.formatted(name, slug)))
            .andExpect(status().isCreated())
            .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }

    private long createPitchApi(String token, long venueId, String name, String type) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/owner/venues/{venueId}/pitches", venueId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"%s","type":"%s"}
                    """.formatted(name, type)))
            .andExpect(status().isCreated())
            .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }

    private Booking insertBooking(long venueId, long pitchId, Instant startAt, Instant endAt, BookingStatus status) {
        Venue venue = venueRepository.getReferenceById(venueId);
        Pitch pitch = pitchRepository.getReferenceById(pitchId);
        Booking b = new Booking();
        b.setVenue(venue);
        b.setPitch(pitch);
        b.setCustomerName("Khách Test");
        b.setPhone("0909000111");
        b.setTeamName("FC Test");
        b.setStartAt(startAt);
        b.setEndAt(endAt);
        b.setPrice(300000);
        b.setStatus(status);
        b.setSource(BookingSource.ONLINE);
        b.setCancelToken("t08-" + UUID.randomUUID());
        b.setSeenByOwner(false);
        return bookingRepository.saveAndFlush(b);
    }

    @Test
    void createAndListPitchesSuccessOrderedByName() throws Exception {
        OwnerVenueFixture fixture = createOwnerAndVenue("t08-create@sanbong.vn", "t08-san-create");

        MvcResult createdB = mockMvc.perform(post("/api/owner/venues/{venueId}/pitches", fixture.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + fixture.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"id":99999,"venueId":1,"name":"  Sân 7B  ","type":"SEVEN","active":false}
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").isNumber())
            .andExpect(jsonPath("$.name").value("Sân 7B"))
            .andExpect(jsonPath("$.type").value("SEVEN"))
            .andExpect(jsonPath("$.active").value(true))
            .andExpect(jsonPath("$.upcomingBookings").value(0))
            .andReturn();

        long idB = objectMapper.readTree(createdB.getResponse().getContentAsString()).get("id").asLong();
        assertThat(idB).isNotEqualTo(99999L);
        assertThat(createdB.getResponse().getHeader(HttpHeaders.LOCATION))
            .endsWith("/api/owner/venues/" + fixture.venueId() + "/pitches/" + idB);

        createPitchApi(fixture.token(), fixture.venueId(), "Sân 5A", "FIVE");

        mockMvc.perform(get("/api/owner/venues/{venueId}/pitches", fixture.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + fixture.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].name").value("Sân 5A"))
            .andExpect(jsonPath("$[1].name").value("Sân 7B"));
    }

    @Test
    void createPitchDuplicateNameCaseInsensitiveReturns409() throws Exception {
        OwnerVenueFixture fixture = createOwnerAndVenue("t08-dup@sanbong.vn", "t08-san-dup");

        createPitchApi(fixture.token(), fixture.venueId(), "San 5A", "FIVE");

        mockMvc.perform(post("/api/owner/venues/{venueId}/pitches", fixture.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + fixture.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"  SAN 5a  ","type":"SEVEN"}
                    """))
            .andExpect(status().isConflict())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(409))
            .andExpect(jsonPath("$.detail").isNotEmpty());
    }

    @Test
    void createPitchExceedingMax30Returns409() throws Exception {
        OwnerVenueFixture fixture = createOwnerAndVenue("t08-max30@sanbong.vn", "t08-san-max30");

        Venue venue = venueRepository.findById(fixture.venueId()).orElseThrow();
        for (int i = 1; i <= 30; i++) {
            Pitch p = new Pitch();
            p.setVenue(venue);
            p.setName("Sân " + String.format("%02d", i));
            p.setType(PitchType.FIVE);
            p.setActive(true);
            pitchRepository.save(p);
        }
        pitchRepository.flush();

        mockMvc.perform(post("/api/owner/venues/{venueId}/pitches", fixture.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + fixture.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Sân 31","type":"FIVE"}
                    """))
            .andExpect(status().isConflict())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(409))
            .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("30")));
    }

    @Test
    void createAndUpdatePitchValidationReturns400FieldErrors() throws Exception {
        OwnerVenueFixture fixture = createOwnerAndVenue("t08-val@sanbong.vn", "t08-san-val");
        long pitchId = createPitchApi(fixture.token(), fixture.venueId(), "Sân Chuẩn", "FIVE");

        // Blank name + missing type
        mockMvc.perform(post("/api/owner/venues/{venueId}/pitches", fixture.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + fixture.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"   ","type":null}
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.errors.name").isNotEmpty())
            .andExpect(jsonPath("$.errors.type").isNotEmpty());

        // Name > 80 characters
        mockMvc.perform(post("/api/owner/venues/{venueId}/pitches", fixture.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + fixture.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"%s","type":"FIVE"}
                    """.formatted("A".repeat(81))))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.name").isNotEmpty());

        // Invalid enum value for type -> 400 with errors.type
        mockMvc.perform(post("/api/owner/venues/{venueId}/pitches", fixture.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + fixture.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Sân Lỗi Type","type":"NINE"}
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.type").isNotEmpty());

        // PUT missing active -> 400 with errors.active
        mockMvc.perform(put("/api/owner/venues/{venueId}/pitches/{pitchId}", fixture.venueId(), pitchId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + fixture.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Sân Chuẩn","type":"FIVE"}
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.active").isNotEmpty());
    }

    @Test
    void updatePitchTypeBlockedWhenUpcomingConfirmedBookingExistsAndAllowedOtherwise() throws Exception {
        OwnerVenueFixture fixture = createOwnerAndVenue("t08-type@sanbong.vn", "t08-san-type");
        long pitchWithFuture = createPitchApi(fixture.token(), fixture.venueId(), "Sân Có Lịch", "FIVE");
        long pitchWithoutFuture = createPitchApi(fixture.token(), fixture.venueId(), "Sân Rảnh", "FIVE");

        Instant futureStart = Instant.now().plus(2, ChronoUnit.DAYS).truncatedTo(ChronoUnit.HOURS);
        insertBooking(fixture.venueId(), pitchWithFuture, futureStart, futureStart.plus(90, ChronoUnit.MINUTES), BookingStatus.CONFIRMED);

        // Past CONFIRMED and future CANCELLED do NOT count as upcoming confirmed bookings
        Instant pastStart = Instant.now().minus(3, ChronoUnit.HOURS).truncatedTo(ChronoUnit.HOURS);
        insertBooking(fixture.venueId(), pitchWithoutFuture, pastStart, pastStart.plus(60, ChronoUnit.MINUTES), BookingStatus.CONFIRMED);
        insertBooking(fixture.venueId(), pitchWithoutFuture, futureStart, futureStart.plus(60, ChronoUnit.MINUTES), BookingStatus.CANCELLED);

        // Changing type with upcoming confirmed booking -> 409
        mockMvc.perform(put("/api/owner/venues/{venueId}/pitches/{pitchId}", fixture.venueId(), pitchWithFuture)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + fixture.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Sân Có Lịch","type":"SEVEN","active":true}
                    """))
            .andExpect(status().isConflict())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(409))
            .andExpect(jsonPath("$.detail").isNotEmpty());

        // Changing type when no upcoming confirmed booking -> 200
        mockMvc.perform(put("/api/owner/venues/{venueId}/pitches/{pitchId}", fixture.venueId(), pitchWithoutFuture)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + fixture.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Sân Đổi Loại","type":"SEVEN","active":true}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.type").value("SEVEN"))
            .andExpect(jsonPath("$.upcomingBookings").value(0));
    }

    @Test
    void deactivatePitchWithUpcomingBookingsAllowedAndPreservesBookings() throws Exception {
        OwnerVenueFixture fixture = createOwnerAndVenue("t08-deact@sanbong.vn", "t08-san-deact");
        long pitchId = createPitchApi(fixture.token(), fixture.venueId(), "Sân Tắt", "FIVE");

        Instant start1 = Instant.now().plus(3, ChronoUnit.DAYS).truncatedTo(ChronoUnit.HOURS);
        Instant start2 = start1.plus(3, ChronoUnit.HOURS);
        Booking b1 = insertBooking(fixture.venueId(), pitchId, start1, start1.plus(60, ChronoUnit.MINUTES), BookingStatus.CONFIRMED);
        Booking b2 = insertBooking(fixture.venueId(), pitchId, start2, start2.plus(60, ChronoUnit.MINUTES), BookingStatus.CONFIRMED);

        mockMvc.perform(put("/api/owner/venues/{venueId}/pitches/{pitchId}", fixture.venueId(), pitchId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + fixture.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Sân Tắt","type":"FIVE","active":false}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.active").value(false))
            .andExpect(jsonPath("$.upcomingBookings").value(2));

        // Verify bookings were NOT auto-cancelled
        assertThat(bookingRepository.findById(b1.getId()).orElseThrow().getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(bookingRepository.findById(b2.getId()).orElseThrow().getStatus()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void ownerACannotAccessOrModifyOwnerBPitchesReturns403() throws Exception {
        OwnerVenueFixture ownerA = createOwnerAndVenue("t08-idor-a@sanbong.vn", "t08-idor-a");
        OwnerVenueFixture ownerB = createOwnerAndVenue("t08-idor-b@sanbong.vn", "t08-idor-b");
        long pitchOfB = createPitchApi(ownerB.token(), ownerB.venueId(), "Sân B", "FIVE");

        mockMvc.perform(get("/api/owner/venues/{venueId}/pitches", ownerB.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token()))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/owner/venues/{venueId}/pitches", ownerB.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Sân Trộm","type":"FIVE"}
                    """))
            .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/owner/venues/{venueId}/pitches/{pitchId}", ownerB.venueId(), pitchOfB)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Sửa Trộm","type":"FIVE","active":false}
                    """))
            .andExpect(status().isForbidden());
    }

    @Test
    void updatePitchWithMismatchedVenueIdReturns404() throws Exception {
        OwnerVenueFixture owner = createOwnerAndVenue("t08-mismatch@sanbong.vn", "t08-venue-a");
        long venueBId = createVenueForToken(owner.token(), "Cụm B", "t08-venue-b");
        long pitchInB = createPitchApi(owner.token(), venueBId, "Sân Của Cụm B", "SEVEN");

        // Using pitchId of venue B under venue A's URL -> 404
        mockMvc.perform(put("/api/owner/venues/{venueId}/pitches/{pitchId}", owner.venueId(), pitchInB)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Đổi Chéo","type":"SEVEN","active":true}
                    """))
            .andExpect(status().isNotFound())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void unauthenticatedPitchRequestsReturn401() throws Exception {
        mockMvc.perform(get("/api/owner/venues/1/pitches")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/owner/venues/1/pitches")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"No Auth","type":"FIVE"}
                    """))
            .andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/owner/venues/1/pitches/1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"No Auth","type":"FIVE","active":true}
                    """))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void inactivePitchHiddenFromPublicVenueEndpoint() throws Exception {
        OwnerVenueFixture fixture = createOwnerAndVenue("t08-pub@sanbong.vn", "t08-san-pub");
        createPitchApi(fixture.token(), fixture.venueId(), "Sân Hoạt Động", "FIVE");
        long inactiveId = createPitchApi(fixture.token(), fixture.venueId(), "Sân Tạm Tắt", "SEVEN");

        mockMvc.perform(put("/api/owner/venues/{venueId}/pitches/{pitchId}", fixture.venueId(), inactiveId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + fixture.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Sân Tạm Tắt","type":"SEVEN","active":false}
                    """))
            .andExpect(status().isOk());

        mockMvc.perform(get("/api/public/venues/{slug}", fixture.slug()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.pitches.length()").value(1))
            .andExpect(jsonPath("$.pitches[0].name").value("Sân Hoạt Động"));
    }

    @Test
    void concurrentCreatePitchWithSameNameAllowsExactlyOne201AndOne409() throws Exception {
        OwnerVenueFixture fixture = createOwnerAndVenue("t08-race@sanbong.vn", "t08-san-race");

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Callable<MvcResult> task = () -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return mockMvc.perform(post("/api/owner/venues/{venueId}/pitches", fixture.venueId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + fixture.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"name":"Sân Tranh Chấp","type":"FIVE"}
                            """))
                    .andReturn();
            };

            Future<MvcResult> f1 = pool.submit(task);
            Future<MvcResult> f2 = pool.submit(task);
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            MvcResult r1 = f1.get(15, TimeUnit.SECONDS);
            MvcResult r2 = f2.get(15, TimeUnit.SECONDS);

            assertThat(List.of(r1.getResponse().getStatus(), r2.getResponse().getStatus()))
                .containsExactlyInAnyOrder(201, 409);
            assertThat(pitchRepository.findByVenueIdOrderByNameAscIdAsc(fixture.venueId())).hasSize(1);
        } finally {
            pool.shutdownNow();
        }
    }
}
