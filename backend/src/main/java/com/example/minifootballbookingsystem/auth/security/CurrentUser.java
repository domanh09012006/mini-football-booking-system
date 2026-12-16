package com.example.minifootballbookingsystem.auth.security;

import com.example.minifootballbookingsystem.common.exception.UnauthorizedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Shared utility for extracting the authenticated user's identity from the current JWT security context.
 */
public final class CurrentUser {

    private CurrentUser() {
    }

    /**
     * Returns the current authenticated user's ID (JWT {@code sub} claim).
     *
     * @return current user ID
     * @throws UnauthorizedException if no valid authenticated {@link AuthUserDetails} is present
     */
    public static Long requireId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthUserDetails userDetails)) {
            throw new UnauthorizedException("Chưa xác thực người dùng");
        }
        return userDetails.getId();
    }
}
