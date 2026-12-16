package com.example.minifootballbookingsystem.venue.util;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Shared normalization, format validation, and reserved-word rules for venue slugs.
 */
public final class VenueSlugs {

    public static final int MIN_LENGTH = 3;
    public static final int MAX_LENGTH = 60;

    public static final String INVALID_FORMAT_MESSAGE =
        "Slug chỉ gồm chữ thường, số và dấu gạch ngang (từ 3 đến 60 ký tự)";
    public static final String RESERVED_MESSAGE =
        "Slug này được hệ thống dành riêng, vui lòng chọn slug khác";
    public static final String TAKEN_MESSAGE =
        "Slug đã được sử dụng, vui lòng chọn slug khác";

    private static final Pattern SLUG_PATTERN = Pattern.compile("^[a-z0-9]+(-[a-z0-9]+)*$");

    /**
     * Reserved slugs blocked from user registration to avoid colliding with system routes.
     */
    public static final Set<String> RESERVED_SLUGS = Set.of(
        "admin",
        "api",
        "login",
        "register",
        "logout",
        "owner",
        "v",
        "app",
        "www",
        "static",
        "assets",
        "docs",
        "swagger-ui",
        "v3",
        "health",
        "actuator",
        "public",
        "auth",
        "dashboard",
        "settings",
        "help",
        "support"
    );

    private VenueSlugs() {
    }

    public static String normalize(String raw) {
        if (raw == null) {
            return null;
        }
        return raw.trim().toLowerCase(Locale.ROOT);
    }

    public static boolean isReserved(String normalizedSlug) {
        return normalizedSlug != null && RESERVED_SLUGS.contains(normalizedSlug);
    }

    public static boolean isValidFormat(String normalizedSlug) {
        if (normalizedSlug == null) {
            return false;
        }
        int len = normalizedSlug.length();
        return len >= MIN_LENGTH
            && len <= MAX_LENGTH
            && SLUG_PATTERN.matcher(normalizedSlug).matches();
    }
}
