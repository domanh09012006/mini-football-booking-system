package com.example.minifootballbookingsystem.auth.service;

import com.example.minifootballbookingsystem.auth.dto.AuthResponse;
import com.example.minifootballbookingsystem.auth.dto.LoginRequest;
import com.example.minifootballbookingsystem.auth.dto.RegisterRequest;
import com.example.minifootballbookingsystem.auth.entity.Role;
import com.example.minifootballbookingsystem.auth.entity.User;
import com.example.minifootballbookingsystem.auth.repository.UserRepository;
import com.example.minifootballbookingsystem.common.exception.ConflictException;
import com.example.minifootballbookingsystem.common.exception.RateLimitExceededException;
import com.example.minifootballbookingsystem.common.exception.UnauthorizedException;
import com.example.minifootballbookingsystem.common.ratelimit.ClientIpResolver;
import com.example.minifootballbookingsystem.common.ratelimit.RateLimitMessages;
import com.example.minifootballbookingsystem.common.ratelimit.RateLimitProperties;
import com.example.minifootballbookingsystem.common.ratelimit.RateLimitResult;
import com.example.minifootballbookingsystem.common.ratelimit.RateLimiter;
import com.example.minifootballbookingsystem.common.util.PhoneNumbers;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Handles owner registration and credential-based login.
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final Duration LOGIN_WINDOW = Duration.ofMinutes(15);
    private static final String LOGIN_FAILED_MESSAGE = "Email hoặc mật khẩu không đúng";
    private static final int BCRYPT_MAX_BYTES = 72;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final RateLimiter rateLimiter;
    private final RateLimitProperties rateLimitProperties;
    private final Clock clock;

    public AuthService(
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        AuthenticationManager authenticationManager,
        JwtService jwtService,
        RateLimiter rateLimiter,
        RateLimitProperties rateLimitProperties,
        Clock clock
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.rateLimiter = rateLimiter;
        this.rateLimitProperties = rateLimitProperties;
        this.clock = clock;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = normalizeEmail(request.email());
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new ConflictException("Email đã được đăng ký");
        }
        String normalizedPhone = PhoneNumbers.normalize(request.phone());
        User user = new User(
            normalizedEmail,
            passwordEncoder.encode(request.password()),
            Role.OWNER,
            normalizedPhone,
            Instant.now(clock)
        );
        User saved = userRepository.save(user);
        return buildAuthResponse(saved);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request, String clientIp) {
        String normalizedEmail = normalizeEmail(request.email());
        boolean limitEnabled = rateLimitProperties.isEnabled();
        String pairKey = "login-ip-email:" + clientIp + ":" + normalizedEmail;
        String ipKey = "login-ip:" + clientIp;
        int pairLimit = rateLimitProperties.getLoginPerIpEmailPer15Min();
        int ipLimit = rateLimitProperties.getLoginPerIpPer15Min();

        // Check rate limits BEFORE verifying password so locked callers cannot brute-force credentials.
        if (limitEnabled) {
            long waitSeconds = 0L;
            if (pairLimit > 0) {
                RateLimitResult pairCheck = rateLimiter.check(pairKey, pairLimit, LOGIN_WINDOW);
                if (!pairCheck.allowed()) {
                    waitSeconds = Math.max(waitSeconds, pairCheck.retryAfterSeconds());
                }
            }
            if (ipLimit > 0) {
                RateLimitResult ipCheck = rateLimiter.check(ipKey, ipLimit, LOGIN_WINDOW);
                if (!ipCheck.allowed()) {
                    waitSeconds = Math.max(waitSeconds, ipCheck.retryAfterSeconds());
                }
            }
            if (waitSeconds > 0L) {
                log.info("bị giới hạn: login (ip={})", ClientIpResolver.maskIp(clientIp));
                throw new RateLimitExceededException(
                    RateLimitMessages.tooManyRequests(waitSeconds),
                    waitSeconds
                );
            }
        }

        if (request.password().getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES) {
            recordLoginFailure(limitEnabled, pairKey, ipKey, pairLimit, ipLimit);
            throw new UnauthorizedException(LOGIN_FAILED_MESSAGE);
        }
        try {
            authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(normalizedEmail, request.password())
            );
        } catch (AuthenticationException ex) {
            recordLoginFailure(limitEnabled, pairKey, ipKey, pairLimit, ipLimit);
            throw new UnauthorizedException(LOGIN_FAILED_MESSAGE);
        }
        User user = userRepository.findByEmail(normalizedEmail)
            .orElseThrow(() -> {
                recordLoginFailure(limitEnabled, pairKey, ipKey, pairLimit, ipLimit);
                return new UnauthorizedException(LOGIN_FAILED_MESSAGE);
            });

        // Clear only the (IP, email) failure counter on success; keep IP-level counter intact.
        if (limitEnabled) {
            rateLimiter.reset(pairKey);
        }
        return buildAuthResponse(user);
    }

    private void recordLoginFailure(boolean limitEnabled, String pairKey, String ipKey, int pairLimit, int ipLimit) {
        if (!limitEnabled) {
            return;
        }
        if (pairLimit > 0) {
            rateLimiter.consume(pairKey, pairLimit, LOGIN_WINDOW);
        }
        if (ipLimit > 0) {
            rateLimiter.consume(ipKey, ipLimit, LOGIN_WINDOW);
        }
    }

    @Transactional(readOnly = true)
    public AuthResponse.UserSummary getCurrentUser(Long userId) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new UnauthorizedException("Vui lòng đăng nhập để tiếp tục"));
        return toUserSummary(user);
    }

    private AuthResponse buildAuthResponse(User user) {
        String token = jwtService.generateToken(user);
        return new AuthResponse(
            token,
            "Bearer",
            jwtService.getExpiresSeconds(),
            toUserSummary(user)
        );
    }

    private static AuthResponse.UserSummary toUserSummary(User user) {
        return new AuthResponse.UserSummary(user.getId(), user.getEmail(), user.getRole(), user.getPhone());
    }

    private static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
