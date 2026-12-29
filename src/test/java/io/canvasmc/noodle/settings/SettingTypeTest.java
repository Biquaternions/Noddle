package io.canvasmc.noodle.settings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

// these read what an admin types into the panel
class SettingTypeTest {

    @ParameterizedTest
    @CsvSource({
        "90s, 90, 90s",
        "120s, 120, 2m",
        "' 7d ', 604800, 7d",
        "36h, 129600, 36h",
        "48h, 172800, 2d",
    })
    void durations(final String text, final long seconds, final String formatted) {
        final Duration parsed = SettingType.DURATION.parse(text);

        assertThat(parsed).isEqualTo(Duration.ofSeconds(seconds));
        assertThat(SettingType.DURATION.format(parsed)).isEqualTo(formatted);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "7", "d", "0s", "-5m", "1w", "1.5h", "7 d", "99999999999999999999d", "9223372036854775807d"})
    void invalidDurations(final String text) {
        assertThatThrownBy(() -> SettingType.DURATION.parse(text)).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @CsvSource({
        "5/10m, 5, 600, 5/10m",
        "' 30 / 120s ', 30, 120, 30/2m",
    })
    void rateLimits(final String text, final int limit, final long seconds, final String formatted) {
        final RateLimit parsed = SettingType.RATE_LIMIT.parse(text);

        assertThat(parsed).isEqualTo(new RateLimit(limit, Duration.ofSeconds(seconds)));
        assertThat(SettingType.RATE_LIMIT.format(parsed)).isEqualTo(formatted);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "5", "5/", "/10m", "0/10m", "-1/10m", "5/0m", "5/10", "5/10m/2", "five/10m"})
    void invalidRateLimits(final String text) {
        assertThatThrownBy(() -> SettingType.RATE_LIMIT.parse(text)).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "0", "-1", "1.5", "2147483648", "ten"})
    void invalidPositiveInts(final String text) {
        assertThatThrownBy(() -> SettingType.POSITIVE_INT.parse(text)).isInstanceOf(IllegalArgumentException.class);
    }

    // anything but the two words would silently read as false with Boolean.parseBoolean
    @ParameterizedTest
    @ValueSource(strings = {"", "yes", "1", "on", "tru"})
    void invalidBooleans(final String text) {
        assertThatThrownBy(() -> SettingType.BOOLEAN.parse(text)).isInstanceOf(IllegalArgumentException.class);
    }

}
