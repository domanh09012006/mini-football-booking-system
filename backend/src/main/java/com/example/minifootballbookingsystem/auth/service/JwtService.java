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
        if (properties.getSecret() == null || properties.getSecret().getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("JWT secret must be at least 32 bytes long");
        }
        this.signingKey = Keys.hmacShaKeyFor(properties.getSecret().getBytes(StandardCharsets.UTF_8));
        this.expiresMinutes = properties.getExpiresMinutes();
        this.clock = clock;
    }

    public String generateToken(User user) {
        Instant now = Instant.now(clock);
        Instant expiresAt = now.plus(expiresMinutes, ChronoUnit.MINUTES);
        return Jwts.builder()
            .subject(user.getEmail())
            .claim("userId", user.getId())
            .claim("role", user.getRole().name())
            .claim("iat", now.getEpochSecond())
            .claim("exp", expiresAt.getEpochSecond())
            .signWith(signingKey)
            .compact();
    }

    public JwtClaims parseAndValidate(String token) {
        Claims claims = Jwts.parser()
            .verifyWith(signingKey)
            .clock(() -> java.util.Date.from(Instant.now(clock)))
            .build()
            .parseSignedClaims(token)
            .getPayload();

        Number userIdNum = claims.get("userId", Number.class);
        String roleName = claims.get("role", String.class);
        if (userIdNum == null || roleName == null || claims.getSubject() == null) {
            throw new JwtException("Missing required JWT claims");
        }
        return new JwtClaims(userIdNum.longValue(), claims.getSubject(), Role.valueOf(roleName));
    }

    public long getExpiresMinutes() {
        return expiresMinutes;
    }

    public record JwtClaims(Long userId, String email, Role role) {
    }
}
