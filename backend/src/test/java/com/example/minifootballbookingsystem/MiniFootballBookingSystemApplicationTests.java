package com.example.minifootballbookingsystem;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.minifootballbookingsystem.auth.entity.User;
import com.example.minifootballbookingsystem.auth.repository.UserRepository;
import com.example.minifootballbookingsystem.booking.dto.OwnerBookingResponse;
import com.example.minifootballbookingsystem.booking.entity.Booking;
import com.example.minifootballbookingsystem.booking.entity.BookingSource;
import com.example.minifootballbookingsystem.booking.entity.BookingStatus;
import com.example.minifootballbookingsystem.booking.repository.BookingRepository;
import com.example.minifootballbookingsystem.booking.service.BookingService;
import com.example.minifootballbookingsystem.common.time.TimeOfDay;
import com.example.minifootballbookingsystem.pitch.entity.Pitch;
import com.example.minifootballbookingsystem.pitch.repository.PitchRepository;
import com.example.minifootballbookingsystem.venue.dto.PublicVenueResponse;
import com.example.minifootballbookingsystem.venue.entity.Venue;
import com.example.minifootballbookingsystem.venue.repository.VenueRepository;
import com.example.minifootballbookingsystem.venue.service.VenueService;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class MiniFootballBookingSystemApplicationTests {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private VenueRepository venueRepository;

    @Autowired
    private PitchRepository pitchRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private VenueService venueService;

    @Autowired
    private BookingService bookingService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void contextLoadsAndFlywaySeededDemoData() {
        User demoOwner = userRepository.findByEmail("demo@sanbong.vn").orElseThrow();
        assertThat(passwordEncoder.matches("demo1234", demoOwner.getPasswordHash())).isTrue();
        assertThat(demoOwner.getPhone()).isEqualTo("0900000000");

        PublicVenueResponse venue = venueService.getPublicVenueBySlug("san-demo");
        assertThat(venue.name()).isEqualTo("Sân Bóng Mini Demo");
        assertThat(venue.pitches()).hasSize(3);
        assertThat(venue.openingHours()).hasSize(7);
        assertThat(venue.openingHours().getFirst().openTime()).isEqualTo(TimeOfDay.of(6, 0));
        assertThat(venue.openingHours().getFirst().closeTime()).isEqualTo(TimeOfDay.END_OF_DAY);
        assertThat(venue.priceRules()).hasSize(12);
        assertThat(venue.priceRules().getFirst().startTime()).isEqualTo(TimeOfDay.of(6, 0));

        LocalDate todayVn = LocalDate.now(ZoneId.of(venue.timezone()));
        List<OwnerBookingResponse> todayBookings =
            bookingService.getOwnerBookingsForDate(venue.id(), demoOwner.getId(), todayVn);
        List<OwnerBookingResponse> tomorrowBookings =
            bookingService.getOwnerBookingsForDate(venue.id(), demoOwner.getId(), todayVn.plusDays(1));

        assertThat(todayBookings).hasSize(5);
        assertThat(tomorrowBookings).hasSize(2);
    }

    @Test
    void overlappingConfirmedBookingsOnSamePitchAreRejectedByConstraint() {
        Venue venue = venueRepository.findBySlug("san-demo").orElseThrow();
        Pitch pitch = pitchRepository.findByVenueIdAndActiveTrueOrderByIdAsc(venue.getId()).getFirst();

        Instant baseStart = Instant.now().plus(15, ChronoUnit.DAYS).truncatedTo(ChronoUnit.HOURS);
        Booking first = buildBooking(venue, pitch, baseStart, baseStart.plus(90, ChronoUnit.MINUTES), BookingStatus.CONFIRMED);
        bookingRepository.saveAndFlush(first);

        Booking overlapping = buildBooking(
            venue,
            pitch,
            baseStart.plus(30, ChronoUnit.MINUTES),
            baseStart.plus(120, ChronoUnit.MINUTES),
            BookingStatus.CONFIRMED
        );
        assertThatThrownBy(() -> bookingRepository.saveAndFlush(overlapping))
            .isInstanceOf(DataIntegrityViolationException.class)
            .hasMessageContaining("no_overlapping_bookings");

        Booking adjacent = buildBooking(
            venue,
            pitch,
            baseStart.plus(90, ChronoUnit.MINUTES),
            baseStart.plus(150, ChronoUnit.MINUTES),
            BookingStatus.CONFIRMED
        );
        Booking savedAdjacent = bookingRepository.saveAndFlush(adjacent);
        assertThat(savedAdjacent.getId()).isNotNull();

        Booking cancelledOverlap = buildBooking(
            venue,
            pitch,
            baseStart,
            baseStart.plus(60, ChronoUnit.MINUTES),
            BookingStatus.CANCELLED
        );
        Booking savedCancelled = bookingRepository.saveAndFlush(cancelledOverlap);
        assertThat(savedCancelled.getId()).isNotNull();
    }

    @Test
    void publicAndOwnerEndpointsEnforceAuthAndOwnership() throws Exception {
        mockMvc.perform(get("/api/public/venues/san-demo"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.slug").value("san-demo"))
            .andExpect(jsonPath("$.pitches.length()").value(3));

        mockMvc.perform(get("/api/owner/venues"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.status").value(401));

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"demo@sanbong.vn","password":"demo1234"}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessToken").isNotEmpty())
            .andReturn();

        JsonNode loginJson = objectMapper.readTree(loginResult.getResponse().getContentAsString());
        String demoToken = loginJson.get("accessToken").asText();

        Venue demoVenue = venueRepository.findBySlug("san-demo").orElseThrow();
        String today = LocalDate.now(ZoneId.of(demoVenue.getTimezone())).toString();

        mockMvc.perform(get("/api/owner/venues/{id}/bookings", demoVenue.getId())
                .param("date", today)
                .header("Authorization", "Bearer " + demoToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(5));

        MvcResult registerResult = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"other-owner@sanbong.vn","password":"password123","phone":"0902 345 678"}
                    """))
            .andExpect(status().isCreated())
            .andReturn();

        String otherToken = objectMapper.readTree(registerResult.getResponse().getContentAsString())
            .get("accessToken")
            .asText();

        mockMvc.perform(get("/api/owner/venues/{id}/bookings", demoVenue.getId())
                .param("date", today)
                .header("Authorization", "Bearer " + otherToken))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.status").value(403));
    }

    private static Booking buildBooking(
        Venue venue,
        Pitch pitch,
        Instant startAt,
        Instant endAt,
        BookingStatus status
    ) {
        Booking booking = new Booking();
        booking.setVenue(venue);
        booking.setPitch(pitch);
        booking.setCustomerName("Khách Test");
        booking.setPhone("0900000001");
        booking.setTeamName("FC Test");
        booking.setStartAt(startAt);
        booking.setEndAt(endAt);
        booking.setPrice(400000);
        booking.setStatus(status);
        booking.setSource(BookingSource.ONLINE);
        booking.setCancelToken("test-" + UUID.randomUUID());
        booking.setSeenByOwner(false);
        return booking;
    }
}
