package com.example.minifootballbookingsystem.pricing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.minifootballbookingsystem.TestcontainersConfiguration;
import com.example.minifootballbookingsystem.common.time.TimeOfDay;
import com.example.minifootballbookingsystem.pitch.entity.PitchType;
import com.example.minifootballbookingsystem.pricing.entity.PriceRule;
import com.example.minifootballbookingsystem.pricing.repository.PriceRuleRepository;
import com.example.minifootballbookingsystem.venue.entity.Venue;
import com.example.minifootballbookingsystem.venue.repository.VenueRepository;
import java.util.List;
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
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class OwnerPriceRuleIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private VenueRepository venueRepository;

    @Autowired
    private PriceRuleRepository priceRuleRepository;

    private record Fixture(String token, long venueId, String slug) {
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
                    {"name":"%s","slug":"%s","address":"50 Cầu Giấy","phone":"0901234567","slotStepMin":30}
                    """.formatted(name, slug)))
            .andExpect(status().isCreated())
            .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }

    private long createRuleApi(String token, long venueId, String json) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/owner/venues/{venueId}/price-rules", venueId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
            .andExpect(status().isCreated())
            .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }

    private void createPitchApi(String token, long venueId, String name, String type) throws Exception {
        mockMvc.perform(post("/api/owner/venues/{venueId}/pitches", venueId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"%s","type":"%s"}
                    """.formatted(name, type)))
            .andExpect(status().isCreated());
    }

    @Test
    void createAndListPriceRulesSuccessWithSortedOrder() throws Exception {
        Fixture f = createOwnerAndVenue("t10-create@sanbong.vn", "t10-create");

        MvcResult rSeven = mockMvc.perform(post("/api/owner/venues/{venueId}/price-rules", f.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + f.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "pitchType": "SEVEN",
                      "weekdays": [5, 1, 3],
                      "startTime": "17:00",
                      "endTime": "22:00",
                      "pricePerHour": 800000,
                      "label": "  Cao điểm sân 7  "
                    }
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.pitchType").value("SEVEN"))
            .andExpect(jsonPath("$.weekdays[0]").value(1))
            .andExpect(jsonPath("$.weekdays[1]").value(3))
            .andExpect(jsonPath("$.weekdays[2]").value(5))
            .andExpect(jsonPath("$.startTime").value("17:00"))
            .andExpect(jsonPath("$.endTime").value("22:00"))
            .andExpect(jsonPath("$.pricePerHour").value(800000))
            .andExpect(jsonPath("$.label").value("Cao điểm sân 7"))
            .andReturn();

        long sevenId = objectMapper.readTree(rSeven.getResponse().getContentAsString()).get("id").asLong();
        assertThat(rSeven.getResponse().getHeader(HttpHeaders.LOCATION))
            .endsWith("/api/owner/venues/" + f.venueId() + "/price-rules/" + sevenId);

        createRuleApi(f.token(), f.venueId(), """
            {"pitchType":"FIVE","weekdays":[6,7],"startTime":"06:00","endTime":"17:00","pricePerHour":350000,"label":"Cuối tuần"}
            """);
        createRuleApi(f.token(), f.venueId(), """
            {"pitchType":"FIVE","weekdays":[1,2,3,4,5],"startTime":"17:00","endTime":"22:00","pricePerHour":500000,"label":"Cao điểm"}
            """);
        createRuleApi(f.token(), f.venueId(), """
            {"pitchType":"FIVE","weekdays":[1,2,3,4,5],"startTime":"06:00","endTime":"17:00","pricePerHour":0,"label":"Miễn phí sáng"}
            """);

        mockMvc.perform(get("/api/owner/venues/{venueId}/price-rules", f.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + f.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(4))
            // Ordered by pitchType (FIVE before SEVEN), then min weekday, then startTime
            .andExpect(jsonPath("$[0].pitchType").value("FIVE"))
            .andExpect(jsonPath("$[0].startTime").value("06:00"))
            .andExpect(jsonPath("$[0].pricePerHour").value(0))
            .andExpect(jsonPath("$[1].pitchType").value("FIVE"))
            .andExpect(jsonPath("$[1].startTime").value("17:00"))
            .andExpect(jsonPath("$[2].pitchType").value("FIVE"))
            .andExpect(jsonPath("$[2].weekdays[0]").value(6))
            .andExpect(jsonPath("$[3].pitchType").value("SEVEN"));
    }

    @Test
    void createOverlappingPriceRuleReturns409WithConflictDetails() throws Exception {
        Fixture f = createOwnerAndVenue("t10-overlap@sanbong.vn", "t10-overlap");

        long existingId = createRuleApi(f.token(), f.venueId(), """
            {"pitchType":"FIVE","weekdays":[1,2,3,4,5],"startTime":"17:00","endTime":"22:00","pricePerHour":500000,"label":"Cao điểm"}
            """);

        mockMvc.perform(post("/api/owner/venues/{venueId}/price-rules", f.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + f.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"pitchType":"FIVE","weekdays":[4,5,6],"startTime":"16:00","endTime":"18:00","pricePerHour":400000,"label":"Chồng giờ"}
                    """))
            .andExpect(status().isConflict())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(409))
            .andExpect(jsonPath("$.conflict.id").value(existingId))
            .andExpect(jsonPath("$.conflict.commonWeekdays[0]").value(4))
            .andExpect(jsonPath("$.conflict.commonWeekdays[1]").value(5))
            .andExpect(jsonPath("$.conflict.startTime").value("17:00"))
            .andExpect(jsonPath("$.conflict.endTime").value("22:00"));
    }

    @Test
    void createAdjacentAndDifferentPitchTypeRulesReturn201() throws Exception {
        Fixture f = createOwnerAndVenue("t10-adj@sanbong.vn", "t10-adj");

        createRuleApi(f.token(), f.venueId(), """
            {"pitchType":"FIVE","weekdays":[1,2,3,4,5],"startTime":"06:00","endTime":"17:00","pricePerHour":300000,"label":"Sáng chiều"}
            """);

        // Adjacent 17:00-22:00 on same pitchType -> 201
        createRuleApi(f.token(), f.venueId(), """
            {"pitchType":"FIVE","weekdays":[1,2,3,4,5],"startTime":"17:00","endTime":"22:00","pricePerHour":500000,"label":"Tối"}
            """);

        // Same 06:00-17:00 on different pitchType (SEVEN) -> 201
        createRuleApi(f.token(), f.venueId(), """
            {"pitchType":"SEVEN","weekdays":[1,2,3,4,5],"startTime":"06:00","endTime":"17:00","pricePerHour":600000,"label":"Sân 7"}
            """);
    }

    @Test
    void createPriceRuleValidationReturns400FieldErrors() throws Exception {
        Fixture f = createOwnerAndVenue("t10-val@sanbong.vn", "t10-val");

        // Empty weekdays, startTime=24:00, price not multiple of 1000, label > 40 chars
        mockMvc.perform(post("/api/owner/venues/{venueId}/price-rules", f.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + f.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "pitchType": "FIVE",
                      "weekdays": [],
                      "startTime": "24:00",
                      "endTime": "24:00",
                      "pricePerHour": 300500,
                      "label": "%s"
                    }
                    """.formatted("L".repeat(41))))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.errors.weekdays").isNotEmpty())
            .andExpect(jsonPath("$.errors.startTime").isNotEmpty())
            .andExpect(jsonPath("$.errors.pricePerHour").isNotEmpty())
            .andExpect(jsonPath("$.errors.label").isNotEmpty());

        // Duplicate weekday, start >= end, negative price
        mockMvc.perform(post("/api/owner/venues/{venueId}/price-rules", f.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + f.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"pitchType":"FIVE","weekdays":[1,1],"startTime":"18:00","endTime":"17:00","pricePerHour":-1000}
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.weekdays").isNotEmpty())
            .andExpect(jsonPath("$.errors.endTime").isNotEmpty())
            .andExpect(jsonPath("$.errors.pricePerHour").isNotEmpty());

        // Out-of-range weekdays (0 and 8), misaligned slot step (06:15 on 30-min venue), price > 10M
        mockMvc.perform(post("/api/owner/venues/{venueId}/price-rules", f.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + f.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"pitchType":"FIVE","weekdays":[0,8],"startTime":"06:15","endTime":"10:00","pricePerHour":10001000}
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.weekdays").isNotEmpty())
            .andExpect(jsonPath("$.errors.startTime").isNotEmpty())
            .andExpect(jsonPath("$.errors.pricePerHour").isNotEmpty());
    }

    @Test
    void createPriceRuleExceedingMax100Returns409() throws Exception {
        Fixture f = createOwnerAndVenue("t10-max100@sanbong.vn", "t10-max100");
        Venue venue = venueRepository.findById(f.venueId()).orElseThrow();

        // Insert 100 non-overlapping 30-minute rules across weekdays/types
        int created = 0;
        PitchType[] types = PitchType.values();
        outer:
        for (PitchType type : types) {
            for (short day = 1; day <= 7; day++) {
                for (int slot = 0; slot < 10; slot++) {
                    PriceRule r = new PriceRule();
                    r.setVenue(venue);
                    r.setPitchType(type);
                    r.setWeekdays(List.of(day));
                    r.setStartTime(TimeOfDay.ofMinutes(slot * 30));
                    r.setEndTime(TimeOfDay.ofMinutes((slot + 1) * 30));
                    r.setPricePerHour(200_000);
                    priceRuleRepository.save(r);
                    if (++created == 100) {
                        break outer;
                    }
                }
            }
        }
        priceRuleRepository.flush();

        mockMvc.perform(post("/api/owner/venues/{venueId}/price-rules", f.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + f.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"pitchType":"ELEVEN","weekdays":[7],"startTime":"20:00","endTime":"22:00","pricePerHour":1000000}
                    """))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("100")));
    }

    @Test
    void updatePriceRuleDoesNotConflictWithSelf() throws Exception {
        Fixture f = createOwnerAndVenue("t10-self@sanbong.vn", "t10-self");

        long ruleId = createRuleApi(f.token(), f.venueId(), """
            {"pitchType":"FIVE","weekdays":[1,2,3],"startTime":"17:00","endTime":"21:00","pricePerHour":500000,"label":"Cũ"}
            """);

        mockMvc.perform(put("/api/owner/venues/{venueId}/price-rules/{ruleId}", f.venueId(), ruleId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + f.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"pitchType":"FIVE","weekdays":[1,2,3,4],"startTime":"16:30","endTime":"22:00","pricePerHour":550000,"label":"Mới"}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(ruleId))
            .andExpect(jsonPath("$.startTime").value("16:30"))
            .andExpect(jsonPath("$.endTime").value("22:00"))
            .andExpect(jsonPath("$.pricePerHour").value(550000))
            .andExpect(jsonPath("$.label").value("Mới"));
    }

    @Test
    void updatePriceRuleOverlappingAnotherRuleReturns409WithConflictDetails() throws Exception {
        Fixture f = createOwnerAndVenue("t10-put-overlap@sanbong.vn", "t10-put-overlap");

        long rule1Id = createRuleApi(f.token(), f.venueId(), """
            {"pitchType":"FIVE","weekdays":[1,2,3],"startTime":"06:00","endTime":"17:00","pricePerHour":300000,"label":"Giờ thường"}
            """);
        long rule2Id = createRuleApi(f.token(), f.venueId(), """
            {"pitchType":"FIVE","weekdays":[1,2,3],"startTime":"17:00","endTime":"22:00","pricePerHour":500000,"label":"Giờ cao điểm"}
            """);

        mockMvc.perform(put("/api/owner/venues/{venueId}/price-rules/{ruleId}", f.venueId(), rule2Id)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + f.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"pitchType":"FIVE","weekdays":[1,2,3],"startTime":"16:00","endTime":"22:00","pricePerHour":500000,"label":"Sửa chồng"}
                    """))
            .andExpect(status().isConflict())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(409))
            .andExpect(jsonPath("$.conflict.id").value(rule1Id))
            .andExpect(jsonPath("$.conflict.commonWeekdays[0]").value(1))
            .andExpect(jsonPath("$.conflict.commonWeekdays[1]").value(2))
            .andExpect(jsonPath("$.conflict.commonWeekdays[2]").value(3))
            .andExpect(jsonPath("$.conflict.startTime").value("06:00"))
            .andExpect(jsonPath("$.conflict.endTime").value("17:00"));
    }

    @Test
    void crossVenueRuleIdReturns404ForPutAndDelete() throws Exception {
        Fixture owner = createOwnerAndVenue("t10-cross@sanbong.vn", "t10-cross-a");
        long venueBId = createVenueForToken(owner.token(), "Cụm B", "t10-cross-b");
        long ruleInB = createRuleApi(owner.token(), venueBId, """
            {"pitchType":"FIVE","weekdays":[1],"startTime":"06:00","endTime":"12:00","pricePerHour":300000}
            """);

        mockMvc.perform(put("/api/owner/venues/{venueId}/price-rules/{ruleId}", owner.venueId(), ruleInB)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"pitchType":"FIVE","weekdays":[1],"startTime":"06:00","endTime":"12:00","pricePerHour":350000}
                    """))
            .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/owner/venues/{venueId}/price-rules/{ruleId}", owner.venueId(), ruleInB)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
            .andExpect(status().isNotFound());
    }

    @Test
    void priceRuleEndpointsEnforceOwnership403AndAuth401() throws Exception {
        Fixture ownerA = createOwnerAndVenue("t10-sec-a@sanbong.vn", "t10-sec-a");
        Fixture ownerB = createOwnerAndVenue("t10-sec-b@sanbong.vn", "t10-sec-b");
        long ruleB = createRuleApi(ownerB.token(), ownerB.venueId(), """
            {"pitchType":"FIVE","weekdays":[1],"startTime":"06:00","endTime":"12:00","pricePerHour":300000}
            """);

        // Owner A -> Owner B's venue -> 403
        mockMvc.perform(get("/api/owner/venues/{venueId}/price-rules", ownerB.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token()))
            .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/owner/venues/{venueId}/price-rules", ownerB.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"pitchType":"FIVE","weekdays":[2],"startTime":"06:00","endTime":"12:00","pricePerHour":300000}
                    """))
            .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/owner/venues/{venueId}/price-rules/{ruleId}", ownerB.venueId(), ruleB)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"pitchType":"FIVE","weekdays":[1],"startTime":"06:00","endTime":"12:00","pricePerHour":350000}
                    """))
            .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/owner/venues/{venueId}/price-rules/{ruleId}", ownerB.venueId(), ruleB)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token()))
            .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/owner/venues/{venueId}/price-rules/coverage", ownerB.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token()))
            .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/owner/venues/{venueId}/price-quote", ownerB.venueId())
                .param("pitchType", "FIVE").param("date", "2026-12-14").param("startTime", "08:00").param("durationMin", "60")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token()))
            .andExpect(status().isForbidden());

        // Unauthenticated -> 401
        mockMvc.perform(get("/api/owner/venues/1/price-rules")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/owner/venues/1/price-rules")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"pitchType":"FIVE","weekdays":[1],"startTime":"06:00","endTime":"12:00","pricePerHour":300000}
                    """))
            .andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/owner/venues/1/price-rules/1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"pitchType":"FIVE","weekdays":[1],"startTime":"06:00","endTime":"12:00","pricePerHour":350000}
                    """))
            .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/owner/venues/1/price-rules/1")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/owner/venues/1/price-rules/coverage")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/owner/venues/1/price-quote")).andExpect(status().isUnauthorized());
    }

    @Test
    void coverageDetectsGapAfterDeletingRuleAndNotesWhenNoOpeningHours() throws Exception {
        Fixture f = createOwnerAndVenue("t10-cov@sanbong.vn", "t10-cov");
        createPitchApi(f.token(), f.venueId(), "Sân 5A", "FIVE");

        // Before setting opening hours -> complete = true with warning note
        mockMvc.perform(get("/api/owner/venues/{venueId}/price-rules/coverage", f.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + f.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.complete").value(true))
            .andExpect(jsonPath("$.gaps.length()").value(0))
            .andExpect(jsonPath("$.notes.length()").value(1));

        // Open Monday 06:00-22:00; rest closed
        mockMvc.perform(put("/api/owner/venues/{venueId}/opening-hours", f.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + f.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    [
                      {"weekday":1,"closed":false,"openTime":"06:00","closeTime":"22:00"},
                      {"weekday":2,"closed":true,"openTime":null,"closeTime":null},
                      {"weekday":3,"closed":true,"openTime":null,"closeTime":null},
                      {"weekday":4,"closed":true,"openTime":null,"closeTime":null},
                      {"weekday":5,"closed":true,"openTime":null,"closeTime":null},
                      {"weekday":6,"closed":true,"openTime":null,"closeTime":null},
                      {"weekday":7,"closed":true,"openTime":null,"closeTime":null}
                    ]
                    """))
            .andExpect(status().isOk());

        createRuleApi(f.token(), f.venueId(), """
            {"pitchType":"FIVE","weekdays":[1],"startTime":"06:00","endTime":"17:00","pricePerHour":300000,"label":"Thường"}
            """);
        long peakId = createRuleApi(f.token(), f.venueId(), """
            {"pitchType":"FIVE","weekdays":[1],"startTime":"17:00","endTime":"22:00","pricePerHour":500000,"label":"Cao điểm"}
            """);

        // Fully covered -> complete = true
        mockMvc.perform(get("/api/owner/venues/{venueId}/price-rules/coverage", f.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + f.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.complete").value(true))
            .andExpect(jsonPath("$.gaps.length()").value(0));

        // Delete peak rule -> coverage reports gap 17:00-22:00 on Monday
        mockMvc.perform(delete("/api/owner/venues/{venueId}/price-rules/{ruleId}", f.venueId(), peakId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + f.token()))
            .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/owner/venues/{venueId}/price-rules/coverage", f.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + f.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.complete").value(false))
            .andExpect(jsonPath("$.gaps.length()").value(1))
            .andExpect(jsonPath("$.gaps[0].pitchType").value("FIVE"))
            .andExpect(jsonPath("$.gaps[0].weekday").value(1))
            .andExpect(jsonPath("$.gaps[0].from").value("17:00"))
            .andExpect(jsonPath("$.gaps[0].to").value("22:00"));
    }

    @Test
    void priceQuoteReturnsBreakdownWhenCoveredAndUnavailableWith200WhenMissing() throws Exception {
        Fixture f = createOwnerAndVenue("t10-quote@sanbong.vn", "t10-quote");
        createRuleApi(f.token(), f.venueId(), """
            {"pitchType":"FIVE","weekdays":[1],"startTime":"06:00","endTime":"17:00","pricePerHour":200000,"label":"Thường"}
            """);
        createRuleApi(f.token(), f.venueId(), """
            {"pitchType":"FIVE","weekdays":[1],"startTime":"17:00","endTime":"22:00","pricePerHour":300000,"label":"Cao điểm"}
            """);

        // Covered across 17:00 boundary (2026-12-14 is Monday)
        mockMvc.perform(get("/api/owner/venues/{venueId}/price-quote", f.venueId())
                .param("pitchType", "FIVE")
                .param("date", "2026-12-14")
                .param("startTime", "16:30")
                .param("durationMin", "90")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + f.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.priceAvailable").value(true))
            .andExpect(jsonPath("$.total").value(400000))
            .andExpect(jsonPath("$.segments.length()").value(2))
            .andExpect(jsonPath("$.segments[0].from").value("16:30"))
            .andExpect(jsonPath("$.segments[0].to").value("17:00"))
            .andExpect(jsonPath("$.segments[0].amount").value(100000))
            .andExpect(jsonPath("$.segments[1].from").value("17:00"))
            .andExpect(jsonPath("$.segments[1].to").value("18:00"))
            .andExpect(jsonPath("$.segments[1].amount").value(300000))
            .andExpect(jsonPath("$.missing.length()").value(0));

        // Missing price (21:30-23:00 -> missing 22:00-23:00) STILL returns 200 with priceAvailable=false
        mockMvc.perform(get("/api/owner/venues/{venueId}/price-quote", f.venueId())
                .param("pitchType", "FIVE")
                .param("date", "2026-12-14")
                .param("startTime", "21:30")
                .param("durationMin", "90")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + f.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.priceAvailable").value(false))
            .andExpect(jsonPath("$.total").isEmpty())
            .andExpect(jsonPath("$.missing.length()").value(1))
            .andExpect(jsonPath("$.missing[0].from").value("22:00"))
            .andExpect(jsonPath("$.missing[0].to").value("23:00"));

        // Invalid duration (not multiple of 15) -> 400
        mockMvc.perform(get("/api/owner/venues/{venueId}/price-quote", f.venueId())
                .param("pitchType", "FIVE")
                .param("date", "2026-12-14")
                .param("startTime", "18:00")
                .param("durationMin", "20")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + f.token()))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.durationMin").isNotEmpty());
    }

    @Test
    void priceQuoteValidatesStartTimeSlotStepAndDurationBounds() throws Exception {
        Fixture f = createOwnerAndVenue("t10-quote-val@sanbong.vn", "t10-quote-val");
        createRuleApi(f.token(), f.venueId(), """
            {"pitchType":"FIVE","weekdays":[1],"startTime":"06:00","endTime":"17:00","pricePerHour":300000,"label":"Thường"}
            """);
        createRuleApi(f.token(), f.venueId(), """
            {"pitchType":"FIVE","weekdays":[1],"startTime":"17:00","endTime":"22:00","pricePerHour":500000,"label":"Cao điểm"}
            """);

        // Odd minute startTime (previously triggered 500 via IllegalArgumentException in PriceCalculator) -> 400
        mockMvc.perform(get("/api/owner/venues/{venueId}/price-quote", f.venueId())
                .param("pitchType", "FIVE")
                .param("date", "2026-12-14")
                .param("startTime", "16:59")
                .param("durationMin", "60")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + f.token()))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.errors.startTime").isNotEmpty());

        // Misaligned slot step (16:15 on slotStepMin=30 venue) -> 400
        mockMvc.perform(get("/api/owner/venues/{venueId}/price-quote", f.venueId())
                .param("pitchType", "FIVE")
                .param("date", "2026-12-14")
                .param("startTime", "16:15")
                .param("durationMin", "60")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + f.token()))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.errors.startTime").isNotEmpty());

        // Invalid durationMin: 20, 0, 500 -> 400
        for (String badDuration : List.of("20", "0", "500")) {
            mockMvc.perform(get("/api/owner/venues/{venueId}/price-quote", f.venueId())
                    .param("pitchType", "FIVE")
                    .param("date", "2026-12-14")
                    .param("startTime", "16:30")
                    .param("durationMin", badDuration)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + f.token()))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors.durationMin").isNotEmpty());
        }

        // Valid startTime and duration -> 200
        mockMvc.perform(get("/api/owner/venues/{venueId}/price-quote", f.venueId())
                .param("pitchType", "FIVE")
                .param("date", "2026-12-14")
                .param("startTime", "16:30")
                .param("durationMin", "90")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + f.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.priceAvailable").value(true))
            .andExpect(jsonPath("$.total").value(650000));
    }

    @Test
    void concurrentCreateOverlappingPriceRulesAllowsExactlyOne201AndOne409() throws Exception {
        Fixture f = createOwnerAndVenue("t10-race@sanbong.vn", "t10-race");

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Callable<MvcResult> task1 = () -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return mockMvc.perform(post("/api/owner/venues/{venueId}/price-rules", f.venueId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + f.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"pitchType":"FIVE","weekdays":[1,2],"startTime":"17:00","endTime":"20:00","pricePerHour":500000,"label":"Rule 1"}
                            """))
                    .andReturn();
            };
            Callable<MvcResult> task2 = () -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return mockMvc.perform(post("/api/owner/venues/{venueId}/price-rules", f.venueId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + f.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"pitchType":"FIVE","weekdays":[2,3],"startTime":"19:00","endTime":"22:00","pricePerHour":550000,"label":"Rule 2"}
                            """))
                    .andReturn();
            };

            Future<MvcResult> f1 = pool.submit(task1);
            Future<MvcResult> f2 = pool.submit(task2);
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            MvcResult r1 = f1.get(15, TimeUnit.SECONDS);
            MvcResult r2 = f2.get(15, TimeUnit.SECONDS);

            assertThat(List.of(r1.getResponse().getStatus(), r2.getResponse().getStatus()))
                .containsExactlyInAnyOrder(201, 409);
            assertThat(priceRuleRepository.findByVenueId(f.venueId())).hasSize(1);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void priceRule2400EndTimeRoundTripsAcrossOwnerAndPublicEndpoints() throws Exception {
        Fixture f = createOwnerAndVenue("t10-2400@sanbong.vn", "t10-2400");

        createRuleApi(f.token(), f.venueId(), """
            {"pitchType":"FIVE","weekdays":[7,6],"startTime":"22:00","endTime":"24:00","pricePerHour":420000,"label":"Đêm cuối tuần"}
            """);

        mockMvc.perform(get("/api/owner/venues/{venueId}/price-rules", f.venueId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + f.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].startTime").value("22:00"))
            .andExpect(jsonPath("$[0].endTime").value("24:00"))
            .andExpect(jsonPath("$[0].weekdays[0]").value(6))
            .andExpect(jsonPath("$[0].weekdays[1]").value(7));

        mockMvc.perform(get("/api/public/venues/{slug}", f.slug()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.ownerId").doesNotExist())
            .andExpect(jsonPath("$.priceRules[0].startTime").value("22:00"))
            .andExpect(jsonPath("$.priceRules[0].endTime").value("24:00"))
            .andExpect(jsonPath("$.priceRules[0].weekdays[0]").value(6))
            .andExpect(jsonPath("$.priceRules[0].weekdays[1]").value(7));
    }

    @Test
    void sanDemoSeedV2CoverageIsCompleteWithNoOverlapsAndPriceQuoteWorks() throws Exception {
        MvcResult login = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"demo@sanbong.vn","password":"demo1234"}
                    """))
            .andExpect(status().isOk())
            .andReturn();
        String demoToken = objectMapper.readTree(login.getResponse().getContentAsString()).get("accessToken").asText();
        Venue sanDemo = venueRepository.findBySlug("san-demo").orElseThrow();

        // Verify seed V2 coverage: complete = true, gaps = [], no overlapping rules (otherwise PriceConfigurationException)
        mockMvc.perform(get("/api/owner/venues/{venueId}/price-rules/coverage", sanDemo.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + demoToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.complete").value(true))
            .andExpect(jsonPath("$.gaps.length()").value(0))
            .andExpect(jsonPath("$.notes.length()").value(0));

        // Verify price-quote on san-demo crossing 17:00 on Monday (2026-12-14): 30m @ 300k + 60m @ 500k = 650k
        mockMvc.perform(get("/api/owner/venues/{venueId}/price-quote", sanDemo.getId())
                .param("pitchType", "FIVE")
                .param("date", "2026-12-14")
                .param("startTime", "16:30")
                .param("durationMin", "90")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + demoToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.priceAvailable").value(true))
            .andExpect(jsonPath("$.total").value(650000))
            .andExpect(jsonPath("$.segments.length()").value(2));

        // Verify price-quote on san-demo late night 22:30-24:00 Saturday (2026-12-19) SEVEN: 90m @ 650k/h = 975k
        mockMvc.perform(get("/api/owner/venues/{venueId}/price-quote", sanDemo.getId())
                .param("pitchType", "SEVEN")
                .param("date", "2026-12-19")
                .param("startTime", "22:30")
                .param("durationMin", "90")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + demoToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.priceAvailable").value(true))
            .andExpect(jsonPath("$.total").value(975000))
            .andExpect(jsonPath("$.segments[0].from").value("22:30"))
            .andExpect(jsonPath("$.segments[0].to").value("24:00"));
    }
}
