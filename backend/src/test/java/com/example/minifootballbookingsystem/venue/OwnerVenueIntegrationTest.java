package com.example.minifootballbookingsystem.venue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.minifootballbookingsystem.TestcontainersConfiguration;
import com.example.minifootballbookingsystem.venue.dto.CreateVenueRequest;
import com.example.minifootballbookingsystem.venue.dto.UpdateVenueRequest;
import com.example.minifootballbookingsystem.venue.entity.Venue;
import com.example.minifootballbookingsystem.venue.repository.VenueRepository;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.util.List;
import java.util.Set;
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
class OwnerVenueIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private VenueRepository venueRepository;

    @Autowired
    private Validator validator;

    private record AuthSession(long userId, String token) {
    }

    private AuthSession registerOwner(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"%s","password":"password123","phone":"0901 234 567"}
                    """.formatted(email)))
            .andExpect(status().isCreated())
            .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return new AuthSession(json.get("user").get("id").asLong(), json.get("accessToken").asText());
    }

    @Test
    void createVenueSuccessReturns201WithLocationNormalizedSlugOwnerFromJwtAndDefaults() throws Exception {
        AuthSession owner = registerOwner("t07-create@sanbong.vn");

        MvcResult result = mockMvc.perform(post("/api/owner/venues")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "id": 999999,
                      "ownerId": 1,
                      "name": "  Sân Bóng Cầu Giấy 1  ",
                      "slug": "  San-Cau-Giay-1  ",
                      "address": "  123 Trần Thái Tông, Cầu Giấy, Hà Nội  ",
                      "phone": "+84 912 345 678",
                      "timezone": "UTC"
                    }
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").isNumber())
            .andExpect(jsonPath("$.name").value("Sân Bóng Cầu Giấy 1"))
            .andExpect(jsonPath("$.slug").value("san-cau-giay-1"))
            .andExpect(jsonPath("$.address").value("123 Trần Thái Tông, Cầu Giấy, Hà Nội"))
            .andExpect(jsonPath("$.phone").value("0912345678"))
            .andExpect(jsonPath("$.timezone").value("Asia/Ho_Chi_Minh"))
            .andExpect(jsonPath("$.slotStepMin").value(30))
            .andExpect(jsonPath("$.minNoticeMin").value(60))
            .andExpect(jsonPath("$.maxAdvanceDays").value(30))
            .andExpect(jsonPath("$.cancelBeforeHours").value(24))
            .andExpect(jsonPath("$.maxPendingPerPhone").value(3))
            .andExpect(jsonPath("$.createdAt").isString())
            .andExpect(jsonPath("$.ownerId").doesNotExist())
            .andExpect(jsonPath("$.owner").doesNotExist())
            .andReturn();

        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        long createdId = body.get("id").asLong();
        assertThat(createdId).isNotEqualTo(999999L);
        assertThat(result.getResponse().getHeader(HttpHeaders.LOCATION))
            .endsWith("/api/owner/venues/" + createdId);

        Venue persisted = venueRepository.findById(createdId).orElseThrow();
        assertThat(persisted.getOwner().getId()).isEqualTo(owner.userId());
        assertThat(persisted.getSlug()).isEqualTo("san-cau-giay-1");
        assertThat(persisted.getPhone()).isEqualTo("0912345678");
    }

    @Test
    void createVenueRejectsDuplicateReservedAndInvalidSlugs() throws Exception {
        AuthSession owner = registerOwner("t07-slug-rules@sanbong.vn");

        mockMvc.perform(post("/api/owner/venues")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "name": "Sân Trùng Slug",
                      "slug": "san-trung-slug",
                      "address": "10 Lý Thường Kiệt",
                      "phone": "0903 111 222"
                    }
                    """))
            .andExpect(status().isCreated());

        // Duplicate slug (case-insensitive) -> 409
        mockMvc.perform(post("/api/owner/venues")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "name": "Sân Trùng Slug Khác Hoa",
                      "slug": "  SAN-TRUNG-SLUG ",
                      "address": "11 Lý Thường Kiệt",
                      "phone": "0903 111 333"
                    }
                    """))
            .andExpect(status().isConflict())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(409))
            .andExpect(jsonPath("$.detail").isNotEmpty());

        // Reserved slugs -> 400 with errors.slug
        for (String reserved : List.of("admin", "API", "login", "v", "swagger-ui", "settings")) {
            mockMvc.perform(post("/api/owner/venues")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {
                          "name": "Sân Reserved",
                          "slug": "%s",
                          "address": "12 Lý Thường Kiệt",
                          "phone": "0903 111 444"
                        }
                        """.formatted(reserved)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors.slug").isNotEmpty());
        }

        // Invalid format / too short / too long -> 400 with errors.slug
        String tooLong = "a".repeat(61);
        for (String invalid : List.of("ab", "-abc", "abc-", "a--b", "san_bong", "sân-việt", tooLong)) {
            mockMvc.perform(post("/api/owner/venues")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {
                          "name": "Sân Invalid Slug",
                          "slug": "%s",
                          "address": "13 Lý Thường Kiệt",
                          "phone": "0903 111 555"
                        }
                        """.formatted(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors.slug").isNotEmpty());
        }
    }

    @Test
    void emptyPhoneReturnsSingleValidationErrorForVenueRequests() {
        Set<ConstraintViolation<CreateVenueRequest>> createPhoneViolations = validator.validate(
            new CreateVenueRequest("Sân Test", "san-test-val", "10 Nguyễn Trãi", "", null, null, null, null, null)
        );
        assertThat(createPhoneViolations)
            .hasSize(1)
            .allSatisfy(v -> {
                assertThat(v.getPropertyPath().toString()).isEqualTo("phone");
                assertThat(v.getMessage()).isEqualTo("Số điện thoại không được để trống");
            });

        Set<ConstraintViolation<UpdateVenueRequest>> updatePhoneViolations = validator.validate(
            new UpdateVenueRequest("Sân Test", "10 Nguyễn Trãi", "   ", null, null, null, null, null)
        );
        assertThat(updatePhoneViolations)
            .hasSize(1)
            .allSatisfy(v -> {
                assertThat(v.getPropertyPath().toString()).isEqualTo("phone");
                assertThat(v.getMessage()).isEqualTo("Số điện thoại không được để trống");
            });
    }

    @Test
    void createValidationReturns400WithFieldErrorsForMissingFieldsAndInvalidPolicies() throws Exception {
        AuthSession owner = registerOwner("t07-validation@sanbong.vn");

        // Missing name, address, phone -> 400 with errors per field
        mockMvc.perform(post("/api/owner/venues")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "name": "",
                      "slug": "san-thieu-truong",
                      "address": "   ",
                      "phone": ""
                    }
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.errors.name").value("Tên cụm sân không được để trống"))
            .andExpect(jsonPath("$.errors.address").value("Địa chỉ không được để trống"))
            .andExpect(jsonPath("$.errors.phone").value("Số điện thoại không được để trống"));

        // Invalid phone, slotStepMin=20, maxAdvanceDays=0, minNoticeMin=-1, cancelBeforeHours=-1, maxPendingPerPhone=0
        mockMvc.perform(post("/api/owner/venues")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "name": "Sân Sai Policy",
                      "slug": "san-sai-policy",
                      "address": "50 Xuân Thủy",
                      "phone": "09012345ab",
                      "slotStepMin": 20,
                      "minNoticeMin": -1,
                      "maxAdvanceDays": 0,
                      "cancelBeforeHours": -2,
                      "maxPendingPerPhone": 0
                    }
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.errors.phone").value("Số điện thoại không hợp lệ (10 số, bắt đầu bằng 0)"))
            .andExpect(jsonPath("$.errors.slotStepMin").isNotEmpty())
            .andExpect(jsonPath("$.errors.minNoticeMin").isNotEmpty())
            .andExpect(jsonPath("$.errors.maxAdvanceDays").isNotEmpty())
            .andExpect(jsonPath("$.errors.cancelBeforeHours").isNotEmpty())
            .andExpect(jsonPath("$.errors.maxPendingPerPhone").isNotEmpty());
    }

    @Test
    void listOwnerVenuesReturnsOnlyCallersVenuesOrderedByCreatedAt() throws Exception {
        AuthSession ownerA = registerOwner("t07-list-a@sanbong.vn");
        AuthSession ownerB = registerOwner("t07-list-b@sanbong.vn");

        mockMvc.perform(post("/api/owner/venues")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Sân A1","slug":"san-a-mot","address":"Địa chỉ A1","phone":"0901000001"}
                    """))
            .andExpect(status().isCreated());

        mockMvc.perform(post("/api/owner/venues")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerB.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Sân B1","slug":"san-b-mot","address":"Địa chỉ B1","phone":"0902000001"}
                    """))
            .andExpect(status().isCreated());

        mockMvc.perform(post("/api/owner/venues")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Sân A2","slug":"san-a-hai","address":"Địa chỉ A2","phone":"0901000002"}
                    """))
            .andExpect(status().isCreated());

        mockMvc.perform(get("/api/owner/venues")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].slug").value("san-a-mot"))
            .andExpect(jsonPath("$[1].slug").value("san-a-hai"))
            .andExpect(jsonPath("$[0].ownerId").doesNotExist());

        mockMvc.perform(get("/api/owner/venues")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerB.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].slug").value("san-b-mot"));
    }

    @Test
    void ownershipAndAuthenticationEnforcedForGetAndPut() throws Exception {
        AuthSession ownerA = registerOwner("t07-idor-a@sanbong.vn");
        AuthSession ownerB = registerOwner("t07-idor-b@sanbong.vn");

        MvcResult createdB = mockMvc.perform(post("/api/owner/venues")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerB.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Sân Riêng B","slug":"san-rieng-b","address":"Địa chỉ B","phone":"0904000001"}
                    """))
            .andExpect(status().isCreated())
            .andReturn();
        long venueBId = objectMapper.readTree(createdB.getResponse().getContentAsString()).get("id").asLong();

        // Owner A tries to GET Owner B's venue -> 403
        mockMvc.perform(get("/api/owner/venues/{id}", venueBId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token()))
            .andExpect(status().isForbidden())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(403));

        // Owner A tries to PUT Owner B's venue -> 403
        mockMvc.perform(put("/api/owner/venues/{id}", venueBId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Đổi Trộm","address":"Địa chỉ khác","phone":"0904000002"}
                    """))
            .andExpect(status().isForbidden())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(403));

        // Non-existent venue ID -> 404
        mockMvc.perform(get("/api/owner/venues/{id}", 9999999L)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token()))
            .andExpect(status().isNotFound())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(404));

        mockMvc.perform(put("/api/owner/venues/{id}", 9999999L)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Không Tồn Tại","address":"Địa chỉ","phone":"0904000003"}
                    """))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.status").value(404));

        // No token -> 401 on every endpoint
        mockMvc.perform(get("/api/owner/venues")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/owner/venues")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"No Auth","slug":"no-auth","address":"Addr","phone":"0901234567"}
                    """))
            .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/owner/venues/{id}", venueBId)).andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/owner/venues/{id}", venueBId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"No Auth","address":"Addr","phone":"0901234567"}
                    """))
            .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/owner/venues/slug-available").param("slug", "test-slug"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void updateVenueIgnoresSlugInRequestBodyAndKeepsOriginalSlugImmutable() throws Exception {
        AuthSession owner = registerOwner("t07-update-slug@sanbong.vn");

        MvcResult created = mockMvc.perform(post("/api/owner/venues")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "name": "Sân Khóa Slug",
                      "slug": "san-khoa-slug",
                      "address": "Địa chỉ gốc",
                      "phone": "0905 111 222"
                    }
                    """))
            .andExpect(status().isCreated())
            .andReturn();
        long venueId = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        // PUT includes "slug": "thu-doi-slug" -> ignored, slug remains "san-khoa-slug"
        mockMvc.perform(put("/api/owner/venues/{id}", venueId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "name": "Sân Khóa Slug Đổi Tên",
                      "slug": "thu-doi-slug",
                      "address": "Địa chỉ mới",
                      "phone": "0905 111 222"
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.slug").value("san-khoa-slug"));

        assertThat(venueRepository.findById(venueId).orElseThrow().getSlug()).isEqualTo("san-khoa-slug");
    }

    @Test
    void updateVenueSuccessUpdatesFieldsAndNormalizesPhone() throws Exception {
        AuthSession owner = registerOwner("t07-update@sanbong.vn");

        MvcResult created = mockMvc.perform(post("/api/owner/venues")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "name": "Sân Gốc",
                      "slug": "san-goc-update",
                      "address": "Địa chỉ gốc",
                      "phone": "0905 111 222"
                    }
                    """))
            .andExpect(status().isCreated())
            .andReturn();
        long venueId = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(put("/api/owner/venues/{id}", venueId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "name": "  Sân Đã Cập Nhật  ",
                      "address": "  99 Nguyễn Chí Thanh, Đống Đa  ",
                      "phone": "(098) 765-4321",
                      "slotStepMin": 15,
                      "minNoticeMin": 30,
                      "maxAdvanceDays": 60,
                      "cancelBeforeHours": 12,
                      "maxPendingPerPhone": 5
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(venueId))
            .andExpect(jsonPath("$.name").value("Sân Đã Cập Nhật"))
            .andExpect(jsonPath("$.slug").value("san-goc-update"))
            .andExpect(jsonPath("$.address").value("99 Nguyễn Chí Thanh, Đống Đa"))
            .andExpect(jsonPath("$.phone").value("0987654321"))
            .andExpect(jsonPath("$.slotStepMin").value(15))
            .andExpect(jsonPath("$.minNoticeMin").value(30))
            .andExpect(jsonPath("$.maxAdvanceDays").value(60))
            .andExpect(jsonPath("$.cancelBeforeHours").value(12))
            .andExpect(jsonPath("$.maxPendingPerPhone").value(5))
            .andExpect(jsonPath("$.ownerId").doesNotExist());

        // Re-fetch via GET /api/owner/venues/{id} to confirm persisted state
        mockMvc.perform(get("/api/owner/venues/{id}", venueId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.slug").value("san-goc-update"))
            .andExpect(jsonPath("$.name").value("Sân Đã Cập Nhật"))
            .andExpect(jsonPath("$.phone").value("0987654321"))
            .andExpect(jsonPath("$.slotStepMin").value(15));
    }

    @Test
    void slugAvailableCoversFreeTakenReservedAndInvalid() throws Exception {
        AuthSession owner = registerOwner("t07-slug-avail@sanbong.vn");

        // Free slug
        mockMvc.perform(get("/api/owner/venues/slug-available")
                .param("slug", "san-moi-chua-dung")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.available").value(true))
            .andExpect(jsonPath("$.reason").doesNotExist());

        // Taken slug (case-insensitive against seeded san-demo)
        mockMvc.perform(get("/api/owner/venues/slug-available")
                .param("slug", "  SAN-DEMO ")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.available").value(false))
            .andExpect(jsonPath("$.reason").value("TAKEN"));

        // Reserved slugs
        for (String reserved : List.of("admin", "v", "Swagger-UI")) {
            mockMvc.perform(get("/api/owner/venues/slug-available")
                    .param("slug", reserved)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.reason").value("RESERVED"));
        }

        // Invalid slugs
        for (String invalid : List.of("ab", "san_sai", "--bad", "")) {
            mockMvc.perform(get("/api/owner/venues/slug-available")
                    .param("slug", invalid)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.reason").value("INVALID"));
        }
    }

    @Test
    void newlyCreatedVenueIsReadableViaPublicEndpointWithoutExposingOwner() throws Exception {
        AuthSession owner = registerOwner("t07-public-check@sanbong.vn");

        mockMvc.perform(post("/api/owner/venues")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "name": "Sân Bóng Công Khai",
                      "slug": "san-bong-cong-khai",
                      "address": "88 Láng Hạ, Hà Nội",
                      "phone": "0906 777 888"
                    }
                    """))
            .andExpect(status().isCreated())
            .andExpect(header().string(HttpHeaders.LOCATION, endsWith("/api/owner/venues/"
                + venueRepository.findBySlug("san-bong-cong-khai").orElseThrow().getId())));

        mockMvc.perform(get("/api/public/venues/san-bong-cong-khai"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Sân Bóng Công Khai"))
            .andExpect(jsonPath("$.slug").value("san-bong-cong-khai"))
            .andExpect(jsonPath("$.address").value("88 Láng Hạ, Hà Nội"))
            .andExpect(jsonPath("$.phone").value("0906777888"))
            .andExpect(jsonPath("$.timezone").value("Asia/Ho_Chi_Minh"))
            .andExpect(jsonPath("$.ownerId").doesNotExist())
            .andExpect(jsonPath("$.owner").doesNotExist());
    }

    @Test
    void concurrentCreateWithSameSlugAllowsExactlyOne201AndOne409() throws Exception {
        AuthSession owner1 = registerOwner("t07-race-1@sanbong.vn");
        AuthSession owner2 = registerOwner("t07-race-2@sanbong.vn");
        String sharedSlug = "san-race-condition-unique";

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Callable<MvcResult> task1 = () -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return mockMvc.perform(post("/api/owner/venues")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner1.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "name": "Sân Tranh Chấp 1",
                              "slug": "%s",
                              "address": "Địa chỉ 1",
                              "phone": "0907 111 222"
                            }
                            """.formatted(sharedSlug)))
                    .andReturn();
            };

            Callable<MvcResult> task2 = () -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return mockMvc.perform(post("/api/owner/venues")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner2.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "name": "Sân Tranh Chấp 2",
                              "slug": "%s",
                              "address": "Địa chỉ 2",
                              "phone": "0907 333 444"
                            }
                            """.formatted(sharedSlug)))
                    .andReturn();
            };

            Future<MvcResult> future1 = pool.submit(task1);
            Future<MvcResult> future2 = pool.submit(task2);

            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            MvcResult res1 = future1.get(15, TimeUnit.SECONDS);
            MvcResult res2 = future2.get(15, TimeUnit.SECONDS);

            List<Integer> statuses = List.of(
                res1.getResponse().getStatus(),
                res2.getResponse().getStatus()
            );
            assertThat(statuses).containsExactlyInAnyOrder(201, 409);

            MvcResult conflictRes = res1.getResponse().getStatus() == 409 ? res1 : res2;
            JsonNode conflictJson = objectMapper.readTree(conflictRes.getResponse().getContentAsString());
            assertThat(conflictJson.get("status").asInt()).isEqualTo(409);
            assertThat(conflictJson.get("detail").asText()).contains("Slug");

            assertThat(venueRepository.findBySlug(sharedSlug)).isPresent();
        } finally {
            pool.shutdownNow();
        }
    }
}
