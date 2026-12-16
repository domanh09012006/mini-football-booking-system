package com.example.minifootballbookingsystem.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.minifootballbookingsystem.auth.config.JwtProperties;
import com.example.minifootballbookingsystem.auth.entity.Role;
import com.example.minifootballbookingsystem.auth.entity.User;
import com.example.minifootballbookingsystem.auth.service.JwtService;
import com.example.minifootballbookingsystem.common.config.ClockConfig;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.security.SignatureException;
import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class JwtServiceTest {

    private static final String VALID_SECRET = "0123456789abcdef0123456789abcdef";

    @Configuration
    @EnableConfigurationProperties(JwtProperties.class)
    static class JwtStartupTestConfig {
    }

    @Test
    void startupFailsWithClearErrorWhenJwtSecretIsShorterThan32Bytes() {
        new ApplicationContextRunner()
            .withUserConfiguration(JwtStartupTestConfig.class, ClockConfig.class, JwtService.class)
            .withPropertyValues("app.jwt.secret=qua-ngan-duoi-32-byte")
            .run(context -> {
                assertThat(context).hasFailed();
                assertThat(context.getStartupFailure())
                    .hasRootCauseInstanceOf(IllegalStateException.class)
                    .hasRootCauseMessage(
                        "Cấu hình JWT không hợp lệ: app.jwt.secret (JWT_SECRET) phải có độ dài tối thiểu 32 byte UTF-8"
                    );
            });
    }

    @Test
    void startupFailsWhenJwtSecretIs31BytesAndSucceedsAt32Bytes() {
        new ApplicationContextRunner()
            .withUserConfiguration(JwtStartupTestConfig.class, ClockConfig.class, JwtService.class)
            .withPropertyValues("app.jwt.secret=" + "a".repeat(31))
            .run(context -> {
                assertThat(context).hasFailed();
                assertThat(context.getStartupFailure()).hasRootCauseInstanceOf(IllegalStateException.class);
            });

        new ApplicationContextRunner()
            .withUserConfiguration(JwtStartupTestConfig.class, ClockConfig.class, JwtService.class)
            .withPropertyValues("app.jwt.secret=" + VALID_SECRET, "app.jwt.expires-minutes=1440")
            .run(context -> {
                assertThat(context).hasNotFailed();
                assertThat(context.getBean(JwtService.class).getExpiresSeconds()).isEqualTo(86400L);
            });
    }

    @Test
    void generatesValidClaimsAndRespectsClockExpirationAndSignature() throws Exception {
        JwtProperties properties = new JwtProperties();
        properties.setSecret(VALID_SECRET);
        properties.setExpiresMinutes(60);

        Instant issuedAt = Instant.parse("2026-12-15T10:00:00Z");
        JwtService issuer = new JwtService(properties, Clock.fixed(issuedAt, ZoneOffset.UTC));

        User user = new User("owner@sanbong.vn", "hash", Role.OWNER, issuedAt);
        Field idField = User.class.getDeclaredField("id");
        idField.setAccessible(true);
        idField.set(user, 42L);

        String token = issuer.generateToken(user);

        // Valid before expiry (59 minutes later)
        JwtService beforeExpiry = new JwtService(properties, Clock.fixed(issuedAt.plus(59, ChronoUnit.MINUTES), ZoneOffset.UTC));
        JwtService.JwtClaims claims = beforeExpiry.parseAndValidate(token);
        assertThat(claims.userId()).isEqualTo(42L);
        assertThat(claims.email()).isEqualTo("owner@sanbong.vn");
        assertThat(claims.role()).isEqualTo(Role.OWNER);

        // Expired after 61 minutes
        JwtService afterExpiry = new JwtService(properties, Clock.fixed(issuedAt.plus(61, ChronoUnit.MINUTES), ZoneOffset.UTC));
        assertThatThrownBy(() -> afterExpiry.parseAndValidate(token))
            .isInstanceOf(ExpiredJwtException.class);

        // Tampered signature rejected
        JwtProperties otherProps = new JwtProperties();
        otherProps.setSecret("fedcba9876543210fedcba9876543210");
        otherProps.setExpiresMinutes(60);
        JwtService otherVerifier = new JwtService(otherProps, Clock.fixed(issuedAt.plus(5, ChronoUnit.MINUTES), ZoneOffset.UTC));
        assertThatThrownBy(() -> otherVerifier.parseAndValidate(token))
            .isInstanceOf(SignatureException.class);
    }
}
