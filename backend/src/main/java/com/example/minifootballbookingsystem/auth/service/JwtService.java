package com.example.minifootballbookingsystem.auth.service;

import com.example.minifootballbookingsystem.auth.config.JwtProperties;
import com.example.minifootballbookingsystem.auth.entity.Role;
import com.example.minifootballbookingsystem.auth.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;

/**
 * Issues and verifies HMAC-SHA256 JWT access tokens.
 */
@Service
public class JwtService {

    private final SecretKey signingKey;
    private final long expiresMinutes;
    private final Clock clock;

    public JwtService(JwtProperties properties, Clock clock) {
        String secret = properties.getSecret();
        if (secret == null || secret.isBlank() || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException(
                "Cấu hình JWT không hợp lệ: app.jwt.secret (JWT_SECRET) phải có độ dài tối thiểu 32 byte UTF-8"
            );
        }
        if (properties.getExpiresMinutes() <= 0) {
            throw new IllegalStateException("Cấu hình JWT không hợp lệ: app.jwt.expires-minutes phải lớn hơn 0");
        }
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expiresMinutes = properties.getExpiresMinutes();
        this.clock = clock;
    }

    public String generateToken(User user) {
        Instant now = Instant.now(clock);
        Instant expiresAt = now.plus(expiresMinutes, ChronoUnit.MINUTES);
        return Jwts.builder()
            .subject(String.valueOf(user.getId()))
            .claim("email", user.getEmail())
            .claim("role", user.getRole().name())
            .issuedAt(Date.from(now))
            .expiration(Date.from(expiresAt))
            .signWith(signingKey)
            .compact();
    }

    public JwtClaims parseAndValidate(String token) {
        Claims claims = Jwts.parser()
            .verifyWith(signingKey)
            .clock(() -> Date.from(Instant.now(clock)))
            .build()
            .parseSignedClaims(token)
            .getPayload();

        String subject = claims.getSubject();
        String email = claims.get("email", String.class);
        String roleName = claims.get("role", String.class);
        if (subject == null || email == null || roleName == null) {
            throw new JwtException("Missing required JWT claims");
        }
        Long userId;
        try {
            userId = Long.valueOf(subject);
        } catch (NumberFormatException ex) {
            throw new JwtException("Invalid subject claim", ex);
        }
        return new JwtClaims(userId, email, Role.valueOf(roleName));
    }

    public long getExpiresMinutes() {
        return expiresMinutes;
    }

    public long getExpiresSeconds() {
        return Math.multiplyExact(expiresMinutes, 60L);
    }

    public record JwtClaims(Long userId, String email, Role role) {
    }
}
