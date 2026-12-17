package com.example.minifootballbookingsystem.common.time;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TimeOfDayTest {

    @Test
    void parsesFormatsAndComputesMinutesAcrossFullRangeIncluding2400() {
        TimeOfDay midnight = TimeOfDay.parse("00:00");
        TimeOfDay morning = TimeOfDay.parse("06:30");
        TimeOfDay endOfDay = TimeOfDay.parse("24:00");

        assertThat(midnight).isEqualTo(TimeOfDay.MIDNIGHT);
        assertThat(midnight.toMinutes()).isEqualTo(0);
        assertThat(midnight.toString()).isEqualTo("00:00");
        assertThat(midnight.toSqlString()).isEqualTo("00:00:00");
        assertThat(midnight.isEndOfDay()).isFalse();

        assertThat(morning.toMinutes()).isEqualTo(390);
        assertThat(morning.hour()).isEqualTo(6);
        assertThat(morning.minute()).isEqualTo(30);
        assertThat(morning.isMultipleOf(30)).isTrue();
        assertThat(morning.isMultipleOf(60)).isFalse();
        assertThat(morning.isBefore(endOfDay)).isTrue();
        assertThat(morning.minutesUntil(endOfDay)).isEqualTo(1050);

        assertThat(endOfDay).isEqualTo(TimeOfDay.END_OF_DAY);
        assertThat(endOfDay.toMinutes()).isEqualTo(1440);
        assertThat(endOfDay.hour()).isEqualTo(24);
        assertThat(endOfDay.minute()).isEqualTo(0);
        assertThat(endOfDay.isEndOfDay()).isTrue();
        assertThat(endOfDay.toString()).isEqualTo("24:00");
        assertThat(endOfDay.toSqlString()).isEqualTo("24:00:00");
        assertThat(endOfDay.isMultipleOf(15)).isTrue();
        assertThat(endOfDay.isMultipleOf(30)).isTrue();
        assertThat(endOfDay.isMultipleOf(60)).isTrue();
        assertThat(endOfDay.isAfter(morning)).isTrue();

        assertThat(TimeOfDay.parseSql("24:00:00")).isEqualTo(TimeOfDay.END_OF_DAY);
        assertThat(TimeOfDay.parseSql("06:00:00")).isEqualTo(TimeOfDay.of(6, 0));
        assertThat(TimeOfDay.fromLocalTime(LocalTime.of(17, 45))).isEqualTo(TimeOfDay.of(17, 45));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "6:00", "24:01", "24:30", "25:00", "12:60", "12:00:00", "abc", "-01:00"})
    void rejectsInvalidApiFormats(String invalid) {
        assertThat(TimeOfDay.tryParse(invalid)).isEmpty();
        assertThatThrownBy(() -> TimeOfDay.parse(invalid))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
