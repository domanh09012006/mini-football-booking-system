package com.example.minifootballbookingsystem.auth.controller;

import com.example.minifootballbookingsystem.auth.dto.AuthResponse;
import com.example.minifootballbookingsystem.auth.dto.LoginRequest;
import com.example.minifootballbookingsystem.auth.dto.RegisterRequest;
import com.example.minifootballbookingsystem.auth.security.CurrentUser;
import com.example.minifootballbookingsystem.auth.service.AuthService;
import com.example.minifootballbookingsystem.common.ratelimit.ClientIpResolver;
import com.example.minifootballbookingsystem.common.ratelimit.RateLimitRule;
import com.example.minifootballbookingsystem.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for owner account registration and login.
 */
@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication", description = "Đăng ký và đăng nhập tài khoản chủ sân")
public class AuthController {

    private final AuthService authService;
    private final ClientIpResolver clientIpResolver;

    public AuthController(AuthService authService, ClientIpResolver clientIpResolver) {
        this.authService = authService;
        this.clientIpResolver = clientIpResolver;
    }

    @PostMapping("/register")
    @RateLimited(RateLimitRule.REGISTER)
    @Operation(summary = "Đăng ký tài khoản chủ sân")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @PostMapping("/login")
    @Operation(summary = "Đăng nhập và nhận JWT")
    public ResponseEntity<AuthResponse> login(
        @Valid @RequestBody LoginRequest request,
        HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(authService.login(request, clientIpResolver.resolve(httpRequest)));
    }

    @GetMapping("/me")
    @Operation(summary = "Lấy thông tin tài khoản hiện tại từ JWT")
    public ResponseEntity<AuthResponse.UserSummary> me() {
        return ResponseEntity.ok(authService.getCurrentUser(CurrentUser.requireId()));
    }
}
