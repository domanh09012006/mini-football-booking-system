package com.example.minifootballbookingsystem.auth.dto;

import com.example.minifootballbookingsystem.auth.entity.Role;

/**
 * Authentication response containing the JWT token and user metadata.
 */
public record AuthResponse(
    String accessToken,
    String tokenType,
    long expiresIn,
    UserSummary user
) {
    public record UserSummary(Long id, String email, Role role, String phone) {
    }
}
