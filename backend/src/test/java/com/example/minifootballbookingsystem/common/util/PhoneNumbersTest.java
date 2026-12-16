package com.example.minifootballbookingsystem.common.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class PhoneNumbersTest {

    @ParameterizedTest
    @CsvSource({
        "'0901 234 567', '0901234567'",
        "'+84 901 234 567', '0901234567'",
        "'84901234567', '0901234567'",
        "'090-123-4567', '0901234567'",
        "'(090) 123 4567', '0901234567'",
        "'0901.234.567', '0901234567'",
        "'(+84) 901.234-567', '0901234567'",
        "'0841234567', '0841234567'"
    })
    void normalizesValidVietnamesePhoneNumbers(String input, String expected) {
        assertThat(PhoneNumbers.isValid(input)).isTrue();
        assertThat(PhoneNumbers.tryNormalize(input)).contains(expected);
        assertThat(PhoneNumbers.normalize(input)).isEqualTo(expected);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
        "   ",
        "123",
        "0901234567890",
        "09012345ab",
        "+840901234567",
        "() - .",
        "1901234567"
    })
    void rejectsInvalidPhoneNumbers(String input) {
        assertThat(PhoneNumbers.isValid(input)).isFalse();
        assertThat(PhoneNumbers.tryNormalize(input)).isEmpty();
        assertThatThrownBy(() -> PhoneNumbers.normalize(input))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage(PhoneNumbers.INVALID_MESSAGE);
    }
}
