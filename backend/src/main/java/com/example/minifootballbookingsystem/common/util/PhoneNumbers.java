package com.example.minifootballbookingsystem.common.util;

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Shared Vietnamese phone number normalization and validation utility.
 * <p>
 * Normalization strips whitespace, dots, hyphens, and parentheses, converts a leading
 * {@code +84} or {@code 84} country prefix to {@code 0}, and requires the result to match
 * {@code ^0[0-9]{9}$}.
 */
public final class PhoneNumbers {

    public static final String INVALID_MESSAGE = "Số điện thoại không hợp lệ (10 số, bắt đầu bằng 0)";

    private static final Pattern SEPARATORS = Pattern.compile("[\\s.\\-()]");
    private static final Pattern VIETNAM_LOCAL_PATTERN = Pattern.compile("^0[0-9]{9}$");

    private PhoneNumbers() {
    }

    /**
     * Normalizes a Vietnamese phone number to 10-digit local format ({@code 0xxxxxxxxx}).
     *
     * @param raw user-supplied phone string
     * @return normalized phone number
     * @throws IllegalArgumentException if {@code raw} is null or invalid after normalization
     */
    public static String normalize(String raw) {
        return tryNormalize(raw)
            .orElseThrow(() -> new IllegalArgumentException(INVALID_MESSAGE));
    }

    /**
     * Attempts to normalize a Vietnamese phone number without throwing.
     *
     * @param raw user-supplied phone string
     * @return normalized phone number if valid, otherwise {@link Optional#empty()}
     */
    public static Optional<String> tryNormalize(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        String cleaned = SEPARATORS.matcher(raw).replaceAll("");
        if (cleaned.isEmpty()) {
            return Optional.empty();
        }
        if (cleaned.startsWith("+84")) {
            cleaned = "0" + cleaned.substring(3);
        } else if (cleaned.startsWith("84")) {
            cleaned = "0" + cleaned.substring(2);
        }
        if (!VIETNAM_LOCAL_PATTERN.matcher(cleaned).matches()) {
            return Optional.empty();
        }
        return Optional.of(cleaned);
    }

    /**
     * Returns {@code true} if {@code raw} normalizes to a valid 10-digit Vietnamese phone number.
     */
    public static boolean isValid(String raw) {
        return tryNormalize(raw).isPresent();
    }
}
