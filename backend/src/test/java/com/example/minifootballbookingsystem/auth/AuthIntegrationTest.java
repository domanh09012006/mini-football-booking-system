package com.example.minifootballbookingsystem.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.minifootballbookingsystem.TestcontainersConfiguration;
import com.example.minifootballbookingsystem.auth.config.JwtProperties;
import com.example.minifootballbookingsystem.auth.dto.RegisterRequest;
import com.example.minifootballbookingsystem.auth.entity.Role;
import com.example.minifootballbookingsystem.auth.entity.User;
import com.example.minifootballbookingsystem.auth.repository.UserRepository;
import com.example.minifootballbookingsystem.auth.service.JwtService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Date;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AuthIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtProperties jwtProperties;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private Validator validator;

    @Test
    void registerSuccessReturns201WithBearerTokenOwnerRoleAndNormalizedEmail() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"  New.Owner@SanBong.VN  ","password":"matkhau123","phone":"+84 901 234 567"}
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.accessToken").isNotEmpty())
            .andExpect(jsonPath("$.tokenType").value("Bearer"))
            .andExpect(jsonPath("$.expiresIn").value(jwtProperties.getExpiresMinutes() * 60))
            .andExpect(jsonPath("$.user.id").isNumber())
            .andExpect(jsonPath("$.user.email").value("new.owner@sanbong.vn"))
            .andExpect(jsonPath("$.user.role").value("OWNER"))
            .andExpect(jsonPath("$.user.phone").value("0901234567"))
            .andReturn();

        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        String token = body.get("accessToken").asText();
        long userId = body.get("user").get("id").asLong();

        // Verify normalized phone persisted in DB
        User persisted = userRepository.findById(userId).orElseThrow();
        assertThat(persisted.getPhone()).isEqualTo("0901234567");

        // Verify JWT payload claims: sub = userId, email, role; phone MUST NOT be in JWT claims
        String payloadJson = new String(
            Base64.getUrlDecoder().decode(token.split("\\.")[1]),
            StandardCharsets.UTF_8
        );
        JsonNode payload = objectMapper.readTree(payloadJson);
        assertThat(payload.get("sub").asText()).isEqualTo(String.valueOf(userId));
        assertThat(payload.get("email").asText()).isEqualTo("new.owner@sanbong.vn");
        assertThat(payload.get("role").asText()).isEqualTo("OWNER");
        assertThat(payload.has("phone")).isFalse();

        // Verify GET /api/auth/me returns the normalized phone
        mockMvc.perform(get("/api/auth/me")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(userId))
            .andExpect(jsonPath("$.email").value("new.owner@sanbong.vn"))
            .andExpect(jsonPath("$.role").value("OWNER"))
            .andExpect(jsonPath("$.phone").value("0901234567"));
    }

    @Test
    void registerIgnoresClientSuppliedRoleAndIdAgainstMassAssignment() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"id":99999,"email":"mass-assign@sanbong.vn","password":"password123","phone":"0901 234 567","role":"ADMIN"}
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.user.role").value("OWNER"))
            .andExpect(jsonPath("$.user.phone").value("0901234567"))
            .andReturn();

        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(body.get("user").get("id").asLong()).isNotEqualTo(99999L);

        User persisted = userRepository.findByEmail("mass-assign@sanbong.vn").orElseThrow();
        assertThat(persisted.getRole()).isEqualTo(Role.OWNER);
        assertThat(persisted.getPhone()).isEqualTo("0901234567");
    }

    @Test
    void registerDuplicateEmailCaseInsensitiveReturns409ProblemDetail() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"Duplicate.Owner@SanBong.VN","password":"password123","phone":"0903111222"}
                    """))
            .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"  DUPLICATE.OWNER@sanbong.vn ","password":"password456","phone":"0903111333"}
                    """))
            .andExpect(status().isConflict())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(409))
            .andExpect(jsonPath("$.detail").isNotEmpty());
    }

    @Test
    void registerValidationRejectsMissingOrInvalidPhoneWithPhoneFieldError() throws Exception {
        // Missing phone
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"no-phone@sanbong.vn","password":"password123"}
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.errors.phone").isNotEmpty());

        // Invalid phone formats
        for (String invalidPhone : new String[]{"123", "0901234567890", "09012345ab"}) {
            mockMvc.perform(post("/api/auth/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {"email":"bad-phone@sanbong.vn","password":"password123","phone":"%s"}
                        """.formatted(invalidPhone)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors.phone").value("Số điện thoại không hợp lệ (10 số, bắt đầu bằng 0)"));
        }
    }

    @Test
    void registerEmptyPhoneReturnsSingleValidationError() throws Exception {
        // Empty phone emits strictly one Bean Validation violation (no duplicate @NotBlank + @ValidVietnamPhone)
        Set<ConstraintViolation<RegisterRequest>> emptyPhoneViolations = validator.validate(
            new RegisterRequest("empty-phone@sanbong.vn", "password123", "")
        );
        assertThat(emptyPhoneViolations)
            .hasSize(1)
            .allSatisfy(v -> {
                assertThat(v.getPropertyPath().toString()).isEqualTo("phone");
                assertThat(v.getMessage()).isEqualTo("Số điện thoại không được để trống");
            });

        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"empty-phone@sanbong.vn","password":"password123","phone":""}
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.errors.phone").value("Số điện thoại không được để trống"));

        // Blank phone also emits strictly one violation
        Set<ConstraintViolation<RegisterRequest>> blankPhoneViolations = validator.validate(
            new RegisterRequest("blank-phone@sanbong.vn", "password123", "   ")
        );
        assertThat(blankPhoneViolations).hasSize(1);

        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"blank-phone@sanbong.vn","password":"password123","phone":"   "}
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.errors.phone").value("Số điện thoại không được để trống"));
    }

    @Test
    void registerValidationRejectsShortPasswordOver72BytesAndInvalidEmailWithFieldErrors() throws Exception {
        // 7-character password
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"short-pass@sanbong.vn","password":"1234567","phone":"0901234567"}
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.errors.password").isNotEmpty());

        // > 72 bytes (73 ASCII chars)
        String ascii73 = "a".repeat(73);
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"long-ascii@sanbong.vn","password":"%s","phone":"0901234567"}
                    """.formatted(ascii73)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.errors.password").isNotEmpty());

        // > 72 UTF-8 bytes despite only 25 characters ('ệ' = 3 bytes UTF-8 -> 25 * 3 = 75 bytes)
        String utf8Over72Bytes = "ệ".repeat(25);
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"long-utf8@sanbong.vn","password":"%s","phone":"0901234567"}
                    """.formatted(utf8Over72Bytes)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.errors.password").isNotEmpty());

        // Invalid email format
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"khong-phai-email","password":"password123","phone":"0901234567"}
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.errors.email").isNotEmpty());

        // Boundary check: exactly 72 UTF-8 bytes is accepted
        String ascii72 = "b".repeat(72);
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"exact-72@sanbong.vn","password":"%s","phone":"090-123-4567"}
                    """.formatted(ascii72)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.user.phone").value("0901234567"));
    }

    @Test
    void loginSuccessAndUnified401MessageForWrongPasswordOrUnknownEmail() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"login-test@sanbong.vn","password":"validpass123","phone":"(090) 888 9999"}
                    """))
            .andExpect(status().isCreated());

        // Valid login (mixed case email normalized)
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"  LOGIN-TEST@sanbong.vn ","password":"validpass123"}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessToken").isNotEmpty())
            .andExpect(jsonPath("$.tokenType").value("Bearer"))
            .andExpect(jsonPath("$.expiresIn").value(jwtProperties.getExpiresMinutes() * 60))
            .andExpect(jsonPath("$.user.email").value("login-test@sanbong.vn"))
            .andExpect(jsonPath("$.user.role").value("OWNER"))
            .andExpect(jsonPath("$.user.phone").value("0908889999"));

        // Wrong password
        MvcResult wrongPass = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"login-test@sanbong.vn","password":"wrongpassword"}
                    """))
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(401))
            .andExpect(jsonPath("$.detail").value("Email hoặc mật khẩu không đúng"))
            .andReturn();

        // Unknown email
        MvcResult unknownEmail = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"nobody-here@sanbong.vn","password":"wrongpassword"}
                    """))
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(401))
            .andExpect(jsonPath("$.detail").value("Email hoặc mật khẩu không đúng"))
            .andReturn();

        JsonNode wrongPassJson = objectMapper.readTree(wrongPass.getResponse().getContentAsString());
        JsonNode unknownEmailJson = objectMapper.readTree(unknownEmail.getResponse().getContentAsString());
        assertThat(wrongPassJson.get("detail").asText()).isEqualTo(unknownEmailJson.get("detail").asText());
        assertThat(wrongPassJson.get("title").asText()).isEqualTo(unknownEmailJson.get("title").asText());

        // Oversized password (> 72 bytes) on login also returns 401 with same message, never 500
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"login-test@sanbong.vn","password":"%s"}
                    """.formatted("x".repeat(80))))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.detail").value("Email hoặc mật khẩu không đúng"));
    }

    @Test
    void loginWithSeededDemoAccountSucceeds() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"demo@sanbong.vn","password":"demo1234"}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessToken").isNotEmpty())
            .andExpect(jsonPath("$.tokenType").value("Bearer"))
            .andExpect(jsonPath("$.expiresIn").value(jwtProperties.getExpiresMinutes() * 60))
            .andExpect(jsonPath("$.user.email").value("demo@sanbong.vn"))
            .andExpect(jsonPath("$.user.role").value("OWNER"))
            .andExpect(jsonPath("$.user.phone").value("0900000000"));
    }

    @Test
    void authMeHandlesValidMissingInvalidSignatureAndExpiredTokens() throws Exception {
        User demoUser = userRepository.findByEmail("demo@sanbong.vn").orElseThrow();
        String validToken = jwtService.generateToken(demoUser);

        // Valid token -> 200
        mockMvc.perform(get("/api/auth/me")
                .header("Authorization", "Bearer " + validToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(demoUser.getId()))
            .andExpect(jsonPath("$.email").value("demo@sanbong.vn"))
            .andExpect(jsonPath("$.role").value("OWNER"))
            .andExpect(jsonPath("$.phone").value("0900000000"));

        // Missing token -> 401 ProblemDetail
        mockMvc.perform(get("/api/auth/me"))
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(401));

        // Token signed with a different secret -> 401 ProblemDetail
        String wrongSecretToken = Jwts.builder()
            .subject(String.valueOf(demoUser.getId()))
            .claim("email", demoUser.getEmail())
            .claim("role", demoUser.getRole().name())
            .issuedAt(Date.from(Instant.now()))
            .expiration(Date.from(Instant.now().plus(1, ChronoUnit.HOURS)))
            .signWith(Keys.hmacShaKeyFor("another-secret-key-at-least-32-bytes-long!".getBytes(StandardCharsets.UTF_8)))
            .compact();

        mockMvc.perform(get("/api/auth/me")
                .header("Authorization", "Bearer " + wrongSecretToken))
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(401));

        // Expired token generated with a past fake Clock -> 401 ProblemDetail
        Clock pastClock = Clock.fixed(
            Instant.now().minus(jwtProperties.getExpiresMinutes() + 10, ChronoUnit.MINUTES),
            ZoneOffset.UTC
        );
        JwtService pastJwtService = new JwtService(jwtProperties, pastClock);
        String expiredToken = pastJwtService.generateToken(demoUser);

        mockMvc.perform(get("/api/auth/me")
                .header("Authorization", "Bearer " + expiredToken))
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void ownerVenuesRequiresTokenAndOwnerRole() throws Exception {
        // Without token -> 401
        mockMvc.perform(get("/api/owner/venues"))
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(401));

        // Authenticated as ADMIN (not OWNER) -> 403 ProblemDetail from AccessDeniedHandler
        User adminUser = userRepository.save(new User(
            "admin-role-check@sanbong.vn",
            passwordEncoder.encode("adminpass123"),
            Role.ADMIN,
            Instant.now()
        ));
        String adminToken = jwtService.generateToken(adminUser);

        mockMvc.perform(get("/api/owner/venues")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isForbidden())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(403));
    }
}
