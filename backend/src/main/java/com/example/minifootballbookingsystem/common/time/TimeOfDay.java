package com.example.minifootballbookingsystem.common.time;

import com.fasterxml.jackson.annotation.JsonValue;
import java.io.Serializable;
import java.time.LocalTime;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Immutable minute-precision time-of-day value object supporting the full half-open daily range
 * {@code 00:00} through {@code 24:00} (0..1440 minutes from midnight).
 *
 * <p>Unlike {@link LocalTime}, this type represents {@code 24:00} (end of day) losslessly so that
 * PostgreSQL {@code TIME '24:00:00'} values round-trip cleanly across opening hours, price rules,
 * and slot/price calculations.
 *
 * <p>Convention: {@code "24:00"} is valid ONLY as an end boundary ({@code closeTime}/{@code endTime}),
 * never as a start boundary ({@code openTime}/{@code startTime}).
 */
public final class TimeOfDay implements Comparable<TimeOfDay>, Serializable {

    private static final long serialVersionUID = 1L;

    public static final int MIN_MINUTES = 0;
    public static final int MAX_MINUTES = 24 * 60; // 1440

    public static final TimeOfDay MIDNIGHT = new TimeOfDay(MIN_MINUTES);
    public static final TimeOfDay END_OF_DAY = new TimeOfDay(MAX_MINUTES);

    private static final Pattern API_PATTERN = Pattern.compile("^([0-9]{2}):([0-9]{2})$");
    private static final Pattern SQL_PATTERN = Pattern.compile("^([0-9]{2}):([0-9]{2})(?::([0-9]{2})(?:\\.[0-9]+)?)?$");

    private final int minutesFromMidnight;

    private TimeOfDay(int minutesFromMidnight) {
        if (minutesFromMidnight < MIN_MINUTES || minutesFromMidnight > MAX_MINUTES) {
            throw new IllegalArgumentException(
                "Giờ trong ngày phải nằm trong khoảng 00:00 đến 24:00 (nhận: " + minutesFromMidnight + " phút)"
            );
        }
        this.minutesFromMidnight = minutesFromMidnight;
    }

    public static TimeOfDay of(int hour, int minute) {
        if (hour == 24 && minute == 0) {
            return END_OF_DAY;
        }
        if (hour < 0 || hour > 23 || minute < 0 || minute > 59) {
            throw new IllegalArgumentException("Giờ không hợp lệ: " + hour + ":" + minute);
        }
        return new TimeOfDay(hour * 60 + minute);
    }

    public static TimeOfDay ofMinutes(int minutesFromMidnight) {
        if (minutesFromMidnight == MIN_MINUTES) {
            return MIDNIGHT;
        }
        if (minutesFromMidnight == MAX_MINUTES) {
            return END_OF_DAY;
        }
        return new TimeOfDay(minutesFromMidnight);
    }

    public static TimeOfDay fromLocalTime(LocalTime localTime) {
        if (localTime == null) {
            throw new IllegalArgumentException("LocalTime không được null");
        }
        return of(localTime.getHour(), localTime.getMinute());
    }

    /**
     * Parses a strict API string in {@code "HH:mm"} format ({@code "00:00"} .. {@code "24:00"}).
     */
    public static TimeOfDay parse(String raw) {
        return tryParse(raw)
            .orElseThrow(() -> new IllegalArgumentException("Định dạng giờ không hợp lệ (yêu cầu HH:mm): " + raw));
    }

    /**
     * Attempts to parse a strict API string in {@code "HH:mm"} format without throwing.
     */
    public static Optional<TimeOfDay> tryParse(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        String trimmed = raw.trim();
        Matcher matcher = API_PATTERN.matcher(trimmed);
        if (!matcher.matches()) {
            return Optional.empty();
        }
        int hour = Integer.parseInt(matcher.group(1));
        int minute = Integer.parseInt(matcher.group(2));
        if (hour == 24 && minute == 0) {
            return Optional.of(END_OF_DAY);
        }
        if (hour < 0 || hour > 23 || minute < 0 || minute > 59) {
            return Optional.empty();
        }
        return Optional.of(ofMinutes(hour * 60 + minute));
    }

    /**
     * Parses a PostgreSQL {@code TIME} text value such as {@code "06:00:00"} or {@code "24:00:00"}.
     */
    public static TimeOfDay parseSql(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        Matcher matcher = SQL_PATTERN.matcher(trimmed);
        if (!matcher.matches()) {
            throw new IllegalArgumentException("Giá trị TIME từ cơ sở dữ liệu không hợp lệ: " + raw);
        }
        int hour = Integer.parseInt(matcher.group(1));
        int minute = Integer.parseInt(matcher.group(2));
        int second = matcher.group(3) != null ? Integer.parseInt(matcher.group(3)) : 0;
        if (second != 0) {
            throw new IllegalArgumentException("Giá trị TIME phải chẵn phút (không hỗ trợ giây lẻ): " + raw);
        }
        return of(hour, minute);
    }

    public int toMinutes() {
        return minutesFromMidnight;
    }

    public int hour() {
        return minutesFromMidnight / 60;
    }

    public int minute() {
        return minutesFromMidnight % 60;
    }

    public boolean isEndOfDay() {
        return minutesFromMidnight == MAX_MINUTES;
    }

    public boolean isMultipleOf(int stepMinutes) {
        if (stepMinutes <= 0) {
            throw new IllegalArgumentException("stepMinutes phải > 0");
        }
        return minutesFromMidnight % stepMinutes == 0;
    }

    public boolean isBefore(TimeOfDay other) {
        return this.minutesFromMidnight < other.minutesFromMidnight;
    }

    public boolean isAfter(TimeOfDay other) {
        return this.minutesFromMidnight > other.minutesFromMidnight;
    }

    public int minutesUntil(TimeOfDay other) {
        return other.minutesFromMidnight - this.minutesFromMidnight;
    }

    public TimeOfDay plusMinutes(int deltaMinutes) {
        return ofMinutes(this.minutesFromMidnight + deltaMinutes);
    }

    public static TimeOfDay min(TimeOfDay a, TimeOfDay b) {
        return a.minutesFromMidnight <= b.minutesFromMidnight ? a : b;
    }

    public static TimeOfDay max(TimeOfDay a, TimeOfDay b) {
        return a.minutesFromMidnight >= b.minutesFromMidnight ? a : b;
    }

    /**
     * Formats as PostgreSQL {@code TIME} literal {@code "HH:mm:00"} (e.g. {@code "24:00:00"}).
     */
    public String toSqlString() {
        return String.format("%02d:%02d:00", hour(), minute());
    }

    /**
     * Formats as API string {@code "HH:mm"} (e.g. {@code "06:00"}, {@code "24:00"}).
     */
    @JsonValue
    @Override
    public String toString() {
        return String.format("%02d:%02d", hour(), minute());
    }

    @Override
    public int compareTo(TimeOfDay other) {
        return Integer.compare(this.minutesFromMidnight, other.minutesFromMidnight);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof TimeOfDay other)) {
            return false;
        }
        return this.minutesFromMidnight == other.minutesFromMidnight;
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(minutesFromMidnight);
    }
}
