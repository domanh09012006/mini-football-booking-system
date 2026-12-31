package com.example.minifootballbookingsystem.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.minifootballbookingsystem.TestcontainersConfiguration;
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
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Security integration tests enforcing route-level authentication across every {@code /api/owner/**}
 * handler discovered via {@link RequestMappingHandlerMapping}, plus booking IDOR & public token isolation.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class OwnerAccessControlIntegrationTest {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;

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

    private record OwnerFixture(
        long userId,
        String token,
        Venue venue,
        Pitch pitch,
        PriceRule priceRule,
        Closure closure,
        Booking booking
    ) {
    }

    private OwnerFixture ownerA;
    private OwnerFixture ownerB;
    private final List<Long> createdOpeningHourIds = new ArrayList<>();

    @BeforeAll
    void setUpFixtures() throws Exception {
        ownerA = createOwnerFixture("a");
        ownerB = createOwnerFixture("b");
    }

    @AfterAll
    void tearDownFixtures() {
        List<Long> venueIds = List.of(ownerA.venue().getId(), ownerB.venue().getId());
        List<Booking> bookings = bookingRepository.findAll().stream()
            .filter(b -> venueIds.contains(b.getVenue().getId()))
            .toList();
        if (!bookings.isEmpty()) {
            bookingRepository.deleteAll(bookings);
        }
        closureRepository.deleteAllById(List.of(ownerA.closure().getId(), ownerB.closure().getId()));
        priceRuleRepository.deleteAllById(List.of(ownerA.priceRule().getId(), ownerB.priceRule().getId()));
        if (!createdOpeningHourIds.isEmpty()) {
            openingHourRepository.deleteAllById(createdOpeningHourIds);
            createdOpeningHourIds.clear();
        }
        pitchRepository.deleteAllById(List.of(ownerA.pitch().getId(), ownerB.pitch().getId()));
        venueRepository.deleteAllById(venueIds);
        userRepository.deleteAllById(List.of(ownerA.userId(), ownerB.userId()));
    }

    private OwnerFixture createOwnerFixture(String label) throws Exception {
        String suffix = label + "-" + UUID.randomUUID().toString().substring(0, 6);
        MvcResult reg = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"idor-%s@example.com","password":"password123","phone":"0901234567"}
                    """.formatted(suffix)))
            .andExpect(status().isCreated())
            .andReturn();
        JsonNode regJson = objectMapper.readTree(reg.getResponse().getContentAsString());
        String token = regJson.get("accessToken").asString();
        long userId = regJson.get("user").get("id").asLong();

        String slug = "san-idor-" + suffix;
        MvcResult vRes = mockMvc.perform(post("/api/owner/venues")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Cụm %s","slug":"%s","address":"10 Nguyễn Trãi","phone":"0901234567"}
                    """.formatted(suffix, slug)))
            .andExpect(status().isCreated())
            .andReturn();
        long venueId = objectMapper.readTree(vRes.getResponse().getContentAsString()).get("id").asLong();
        Venue venue = venueRepository.findById(venueId).orElseThrow();

        for (int weekday = 1; weekday <= 7; weekday++) {
            OpeningHour oh = new OpeningHour();
            oh.setVenue(venue);
            oh.setWeekday((short) weekday);
            oh.setOpenTime(TimeOfDay.parse("06:00"));
            oh.setCloseTime(TimeOfDay.parse("24:00"));
            createdOpeningHourIds.add(openingHourRepository.save(oh).getId());
        }

        Pitch pitch = new Pitch();
        pitch.setVenue(venue);
        pitch.setName("Sân 5 " + label.toUpperCase());
        pitch.setType(PitchType.FIVE);
        pitch.setActive(true);
        pitch = pitchRepository.saveAndFlush(pitch);

        PriceRule rule = new PriceRule();
        rule.setVenue(venue);
        rule.setPitchType(PitchType.FIVE);
        rule.setWeekdays(List.of((short) 1, (short) 2, (short) 3, (short) 4, (short) 5, (short) 6, (short) 7));
        rule.setStartTime(TimeOfDay.parse("06:00"));
        rule.setEndTime(TimeOfDay.parse("24:00"));
        rule.setPricePerHour(400_000);
        rule.setLabel("Đồng giá");
        rule = priceRuleRepository.saveAndFlush(rule);

        LocalDate futureDate = LocalDate.now(VN_ZONE).plusDays(3);
        Closure closure = new Closure();
        closure.setPitch(pitch);
        closure.setStartAt(futureDate.atTime(10, 0).atZone(VN_ZONE).toInstant());
        closure.setEndAt(futureDate.atTime(11, 0).atZone(VN_ZONE).toInstant());
        closure.setReason("Bảo trì " + label);
        closure = closureRepository.saveAndFlush(closure);

        Booking booking = new Booking();
        booking.setVenue(venue);
        booking.setPitch(pitch);
        booking.setCustomerName("Khách " + label.toUpperCase());
        booking.setPhone("0908777666");
        booking.setTeamName("FC " + label.toUpperCase());
        booking.setStartAt(futureDate.atTime(18, 0).atZone(VN_ZONE).toInstant());
        booking.setEndAt(futureDate.atTime(19, 30).atZone(VN_ZONE).toInstant());
        booking.setPrice(600_000);
        booking.setStatus(BookingStatus.CONFIRMED);
        booking.setSource(BookingSource.ONLINE);
        booking.setCancelToken(randomCancelToken());
        booking.setSeenByOwner(false);
        booking.setCreatedAt(Instant.now());
        booking = bookingRepository.saveAndFlush(booking);

        return new OwnerFixture(userId, token, venue, pitch, rule, closure, booking);
    }

    private static String randomCancelToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    Stream<Arguments> allOwnerRoutes() {
        List<Arguments> routes = new ArrayList<>();
        for (Map.Entry<RequestMappingInfo, HandlerMethod> entry : handlerMapping.getHandlerMethods().entrySet()) {
            RequestMappingInfo info = entry.getKey();
            for (String pattern : info.getPatternValues()) {
                if (!pattern.startsWith("/api/owner")) {
                    continue;
                }
                for (RequestMethod requestMethod : info.getMethodsCondition().getMethods()) {
                    routes.add(Arguments.of(requestMethod.name(), pattern));
                }
            }
        }
        routes.sort(Comparator.comparing((Arguments a) -> (String) a.get()[1])
            .thenComparing(a -> (String) a.get()[0]));
        assertThat(routes).as("Phải tìm thấy ít nhất một endpoint dưới /api/owner/**").isNotEmpty();
        return routes.stream();
    }

    @ParameterizedTest(name = "Route coverage 401 & cross-owner check: {0} {1}")
    @MethodSource("allOwnerRoutes")
    void everyOwnerRoute_requiresAuth401_andRejectsCrossOwnerResourceAccess(String methodName, String pattern)
        throws Exception {
        // 1. Mọi endpoint /api/owner/** khi KHÔNG có token phải trả 401
        MockHttpServletRequestBuilder unauthReq = buildRequestForRoute(
            HttpMethod.valueOf(methodName), pattern, ownerB, null
        );
        mockMvc.perform(unauthReq).andExpect(status().isUnauthorized());

        // 2. Với mọi endpoint có biến đường dẫn tài nguyên ({id}, {venueId}, {pitchId}, {ruleId}, {closureId}):
        //    Owner A dùng ID thật của Owner B không bao giờ được nhận 2xx (chỉ được 403 hoặc 404).
        if (pattern.contains("{")) {
            MockHttpServletRequestBuilder crossOwnerReq = buildRequestForRoute(
                HttpMethod.valueOf(methodName), pattern, ownerB, ownerA.token()
            );
            int statusCode = mockMvc.perform(crossOwnerReq).andReturn().getResponse().getStatus();
            assertThat(statusCode)
                .as("%s %s với token owner khác không bao giờ được trả 2xx (nhận %d)", methodName, pattern, statusCode)
                .isIn(403, 404);
        } else if ("GET".equals(methodName) && "/api/owner/venues".equals(pattern)) {
            // Endpoint collection của chủ sân chỉ trả cụm sân của chính chủ A, không lẫn cụm của B
            MvcResult res = mockMvc.perform(get(pattern).header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token()))
                .andExpect(status().isOk())
                .andReturn();
            assertThat(res.getResponse().getContentAsString()).doesNotContain(ownerB.venue().getSlug());
        } else if ("POST".equals(methodName) && "/api/owner/venues".equals(pattern)) {
            // Thử tạo cụm sân giả mạo trùng slug của B hoặc kèm ownerId của B -> bị chặn 409 (không tạo cho B)
            mockMvc.perform(buildRequestForRoute(HttpMethod.POST, pattern, ownerB, ownerA.token()))
                .andExpect(status().isConflict());
        }
    }

    private MockHttpServletRequestBuilder buildRequestForRoute(
        HttpMethod method,
        String pattern,
        OwnerFixture target,
        String bearerToken
    ) {
        String resolvedPath = pattern;
        if (pattern.startsWith("/api/owner/bookings/")) {
            resolvedPath = resolvedPath.replace("{id}", String.valueOf(target.booking().getId()));
        } else {
            resolvedPath = resolvedPath
                .replace("{venueId}", String.valueOf(target.venue().getId()))
                .replace("{id}", String.valueOf(target.venue().getId()))
                .replace("{pitchId}", String.valueOf(target.pitch().getId()))
                .replace("{ruleId}", String.valueOf(target.priceRule().getId()))
                .replace("{closureId}", String.valueOf(target.closure().getId()));
        }

        MockHttpServletRequestBuilder builder = request(method, resolvedPath);
        if (bearerToken != null) {
            builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + bearerToken);
        }

        String dateStr = LocalDate.now(VN_ZONE).plusDays(4).toString();
        Instant startAt = LocalDate.now(VN_ZONE).plusDays(4).atTime(18, 0).atZone(VN_ZONE).toInstant();
        Instant endAt = startAt.plusSeconds(3600);

        if ("/api/owner/venues/slug-available".equals(pattern)) {
            builder.param("slug", target.venue().getSlug());
        } else if (pattern.endsWith("/bookings") && method == HttpMethod.GET) {
            builder.param("date", dateStr);
        } else if (pattern.endsWith("/price-quote")) {
            builder.param("pitchType", "FIVE")
                .param("date", dateStr)
                .param("startTime", "18:00")
                .param("durationMin", "60");
        } else if (method == HttpMethod.POST || method == HttpMethod.PUT || method == HttpMethod.PATCH) {
            builder.contentType(MediaType.APPLICATION_JSON);
            builder.content(sampleJsonBody(pattern, method, target, startAt, endAt));
        }

        return builder;
    }

    private String sampleJsonBody(
        String pattern,
        HttpMethod method,
        OwnerFixture target,
        Instant startAt,
        Instant endAt
    ) {
        if ("/api/owner/venues".equals(pattern)) {
            return """
                {"name":"Hack Venue","slug":"%s","address":"10 Lê Lợi","phone":"0901234567","ownerId":%d}
                """.formatted(target.venue().getSlug(), target.userId());
        }
        if ("/api/owner/venues/{id}".equals(pattern)) {
            return """
                {"name":"Sửa Trái Phép","address":"10 Lê Lợi","phone":"0901234567"}
                """;
        }
        if (pattern.endsWith("/pitches") || pattern.endsWith("/pitches/{pitchId}")) {
            return method == HttpMethod.PUT
                ? """
                    {"name":"Sân Hack","type":"FIVE","active":false}
                    """
                : """
                    {"name":"Sân Hack","type":"FIVE"}
                    """;
        }
        if (pattern.endsWith("/opening-hours")) {
            return """
                [{"weekday":1,"closed":false,"openTime":"06:00","closeTime":"22:00"}]
                """;
        }
        if (pattern.endsWith("/closures")) {
            return """
                {"pitchIds":[%d],"startAt":"%s","endAt":"%s","reason":"Hack"}
                """.formatted(target.pitch().getId(), startAt, endAt);
        }
        if (pattern.contains("/price-rules")) {
            return """
                {"pitchType":"FIVE","weekdays":[1],"startTime":"06:00","endTime":"12:00","pricePerHour":300000,"label":"Sáng"}
                """;
        }
        if (pattern.endsWith("/bookings") && method == HttpMethod.POST) {
            return """
                {"pitchId":%d,"startAt":"%s","durationMin":60,"customerName":"Khách Hack","phone":"0901234567"}
                """.formatted(target.pitch().getId(), startAt);
        }
        if (pattern.endsWith("/status")) {
            return "{\"status\":\"CANCELLED\"}";
        }
        return "{}";
    }

    @Test
    void bookingIdor_crossOwnerBlocked_andPublicTokensIsolatedWithoutSensitiveData() throws Exception {
        long bookingBId = ownerB.booking().getId();
        LocalDate bookingDate = LocalDate.now(VN_ZONE).plusDays(3);

        // 1. Chủ A không thể đổi status hoặc đánh dấu seen booking của chủ B -> 403
        mockMvc.perform(patch("/api/owner/bookings/{id}/status", bookingBId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"CANCELLED\"}"))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/owner/bookings/{id}/seen", bookingBId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token()))
            .andExpect(status().isForbidden());

        Booking bAfter = bookingRepository.findById(bookingBId).orElseThrow();
        assertThat(bAfter.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(bAfter.getSeenByOwner()).isFalse();

        // 2. Danh sách & unseen-count của chủ A không lẫn booking của chủ B; gọi trực tiếp cụm B -> 403
        mockMvc.perform(get("/api/owner/venues/{id}/bookings", ownerA.venue().getId())
                .param("date", bookingDate.toString())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].id").value(ownerA.booking().getId()));

        mockMvc.perform(get("/api/owner/venues/{id}/bookings", ownerB.venue().getId())
                .param("date", bookingDate.toString())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token()))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/owner/venues/{id}/bookings/unseen-count", ownerB.venue().getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token()))
            .andExpect(status().isForbidden());

        // 3. Tạo thủ công vào cụm B (403) hoặc ghép pitch của B vào cụm A (404)
        Instant manualStart = LocalDate.now(VN_ZONE).plusDays(5).atTime(18, 0).atZone(VN_ZONE).toInstant();
        mockMvc.perform(post("/api/owner/venues/{id}/bookings", ownerB.venue().getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"pitchId":%d,"startAt":"%s","durationMin":60,"customerName":"Chặn B","phone":"0901234567"}
                    """.formatted(ownerB.pitch().getId(), manualStart)))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/owner/venues/{id}/bookings", ownerA.venue().getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"pitchId":%d,"startAt":"%s","durationMin":60,"customerName":"Chặn Sân B","phone":"0901234567"}
                    """.formatted(ownerB.pitch().getId(), manualStart)))
            .andExpect(status().isNotFound());

        // 4. ID booking không tồn tại -> 404
        mockMvc.perform(patch("/api/owner/bookings/{id}/status", 999_999_999L)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"CANCELLED\"}"))
            .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/owner/bookings/{id}/seen", 999_999_999L)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token()))
            .andExpect(status().isNotFound());

        // 5. Public token: cancelTokenA không tác động booking B; token sai/lạ cùng 404; không lộ id, SĐT, ownerId
        MvcResult publicGetA = mockMvc.perform(get("/api/public/bookings/{token}", ownerA.booking().getCancelToken()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.venue.slug").value(ownerA.venue().getSlug()))
            .andReturn();
        assertThat(publicGetA.getResponse().getContentAsString())
            .doesNotContain("ownerId")
            .doesNotContain("0908777666")
            .doesNotContain("\"id\":");

        mockMvc.perform(post("/api/public/bookings/{token}/cancel", ownerA.booking().getCancelToken()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("CANCELLED"));

        assertThat(bookingRepository.findById(bookingBId).orElseThrow().getStatus())
            .isEqualTo(BookingStatus.CONFIRMED);

        MvcResult badTokenRes = mockMvc.perform(get("/api/public/bookings/{token}", "bad!token"))
            .andExpect(status().isNotFound())
            .andReturn();
        MvcResult unknownTokenRes = mockMvc.perform(get("/api/public/bookings/{token}", randomCancelToken()))
            .andExpect(status().isNotFound())
            .andReturn();
        assertThat(objectMapper.readTree(badTokenRes.getResponse().getContentAsString()).get("detail").asString())
            .isEqualTo(objectMapper.readTree(unknownTokenRes.getResponse().getContentAsString()).get("detail").asString());
    }
}
