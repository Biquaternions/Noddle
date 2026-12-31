package io.canvasmc.noodle.settings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SettingTypeTest {

    @Test
    void aDurationIsAWholeNumberOfSeconds() {
        final Duration parsed = SettingType.DURATION.parse(" 604800 ");

        assertThat(parsed).isEqualTo(Duration.ofDays(7));
        assertThat(SettingType.DURATION.format(parsed)).isEqualTo("604800");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "0", "7d", "1.5", "9223372036854775808"})
    void invalidDurations(final String text) {
        assertThatThrownBy(() -> SettingType.DURATION.parse(text)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aRateLimitIsACountAndSeconds() {
        final RateLimit parsed = SettingType.RATE_LIMIT.parse(" 30 / 120 ");

        assertThat(parsed).isEqualTo(new RateLimit(30, Duration.ofMinutes(2)));
        assertThat(SettingType.RATE_LIMIT.format(parsed)).isEqualTo("30/120");
    }

    @ParameterizedTest
    @ValueSource(strings = {"5", "0/600", "5/0", "5/10m", "5/600/2"})
    void invalidRateLimits(final String text) {
        assertThatThrownBy(() -> SettingType.RATE_LIMIT.parse(text)).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "1.5", "2147483648"})
    void invalidPositiveInts(final String text) {
        assertThatThrownBy(() -> SettingType.POSITIVE_INT.parse(text)).isInstanceOf(IllegalArgumentException.class);
    }

    // anything but the two words would silently read as false with Boolean.parseBoolean
    @ParameterizedTest
    @ValueSource(strings = {"", "yes"})
    void invalidBooleans(final String text) {
        assertThatThrownBy(() -> SettingType.BOOLEAN.parse(text)).isInstanceOf(IllegalArgumentException.class);
    }

}
