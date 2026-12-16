package com.example.minifootballbookingsystem.auth.service;

import com.example.minifootballbookingsystem.auth.dto.AuthResponse;
import com.example.minifootballbookingsystem.auth.dto.LoginRequest;
import com.example.minifootballbookingsystem.auth.dto.RegisterRequest;
import com.example.minifootballbookingsystem.auth.entity.Role;
import com.example.minifootballbookingsystem.auth.entity.User;
import com.example.minifootballbookingsystem.auth.repository.UserRepository;
import com.example.minifootballbookingsystem.common.exception.ConflictException;
import com.example.minifootballbookingsystem.common.exception.UnauthorizedException;
import com.example.minifootballbookingsystem.common.util.PhoneNumbers;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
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

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final Clock clock;

    public AuthService(
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        AuthenticationManager authenticationManager,
        JwtService jwtService,
        Clock clock
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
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

    private static final int BCRYPT_MAX_BYTES = 72;

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = normalizeEmail(request.email());
        if (request.password().getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES) {
            throw new UnauthorizedException("Email hoặc mật khẩu không đúng");
        }
        try {
            authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(normalizedEmail, request.password())
            );
        } catch (AuthenticationException ex) {
            throw new UnauthorizedException("Email hoặc mật khẩu không đúng");
        }
        User user = userRepository.findByEmail(normalizedEmail)
            .orElseThrow(() -> new UnauthorizedException("Email hoặc mật khẩu không đúng"));
        return buildAuthResponse(user);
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
