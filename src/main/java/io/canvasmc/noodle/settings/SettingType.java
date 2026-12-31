package io.canvasmc.noodle.settings;

import java.time.Duration;
import java.util.function.Function;
import org.jspecify.annotations.NullMarked;

/**
 * How a setting's value is written as text. Durations are whole seconds, rate limits {@code count/seconds}.
 */
@NullMarked
public interface SettingType<T> {

    // far above any sensible value, far below what dates and timers can hold
    Duration MAX_DURATION = Duration.ofDays(36_500);

    SettingType<Boolean> BOOLEAN = of("boolean", SettingType::parseBoolean, String::valueOf);
    SettingType<Integer> POSITIVE_INT = of(
            "integer",
            (text) -> (int) parsePositive(text.strip(), Integer.MAX_VALUE, "a whole number of at least 1"),
            (value) -> String.valueOf(requirePositive(value))
    );
    SettingType<Long> POSITIVE_LONG = of(
            "integer",
            (text) -> parsePositive(text.strip(), Long.MAX_VALUE, "a whole number of at least 1"),
            (value) -> String.valueOf(requirePositive(value))
    );
    SettingType<Duration> DURATION = of("duration", SettingType::parseDuration, SettingType::formatDuration);
    SettingType<RateLimit> RATE_LIMIT = of("rate-limit", SettingType::parseRateLimit, SettingType::formatRateLimit);

    /**
     * What the admin panel picks the editor by.
     */
    String name();

    T parse(String text) throws IllegalArgumentException;

    String format(T value);

    private static <T> SettingType<T> of(
            final String name,
            final Function<String, T> parser,
            final Function<T, String> formatter
    ) {
        return new SettingType<>() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public T parse(final String text) {
                return parser.apply(text);
            }

            @Override
            public String format(final T value) {
                return formatter.apply(value);
            }

            @Override
            public String toString() {
                return name;
            }
        };
    }

    private static Boolean parseBoolean(final String text) {
        final String stripped = text.strip();
        if (stripped.equalsIgnoreCase("true")) {
            return Boolean.TRUE;
        }
        if (stripped.equalsIgnoreCase("false")) {
            return Boolean.FALSE;
        }
        throw new IllegalArgumentException("Expected true or false, got '" + stripped + "'");
    }

    private static long parsePositive(final String text, final long max, final String expected) {
        if (text.isEmpty() || !text.chars().allMatch((c) -> c >= '0' && c <= '9')) {
            throw new IllegalArgumentException("Expected " + expected + ", got '" + text + "'");
        }
        final long value;
        try {
            value = Long.parseLong(text);
        } catch (final NumberFormatException e) {
            throw new IllegalArgumentException("'" + text + "' is too large, the most is " + max);
        }
        if (value > max) {
            throw new IllegalArgumentException("'" + text + "' is too large, the most is " + max);
        }
        if (value < 1) {
            throw new IllegalArgumentException("Expected " + expected + ", got '" + text + "'");
        }
        return value;
    }

    private static <N extends Number> N requirePositive(final N value) {
        if (value.longValue() < 1) {
            throw new IllegalArgumentException("Expected a whole number of at least 1, got " + value);
        }
        return value;
    }

    private static Duration parseDuration(final String text) {
        return Duration.ofSeconds(parsePositive(text.strip(), MAX_DURATION.toSeconds(),
                "a whole number of seconds, at least 1"));
    }

    private static String formatDuration(final Duration value) {
        if (!value.isPositive() || value.getNano() != 0) {
            throw new IllegalArgumentException("Expected a positive whole number of seconds, got " + value);
        }
        return String.valueOf(value.getSeconds());
    }

    private static RateLimit parseRateLimit(final String text) {
        final String stripped = text.strip();
        final int slash = stripped.indexOf('/');
        if (slash < 0 || stripped.indexOf('/', slash + 1) >= 0) {
            throw new IllegalArgumentException(
                    "Expected a count, a slash and a number of seconds, like 5/600, got '" + stripped + "'"
            );
        }
        final int limit = (int) parsePositive(
                stripped.substring(0, slash).strip(), Integer.MAX_VALUE, "a count of at least 1 before the slash"
        );
        final Duration window = parseDuration(stripped.substring(slash + 1));
        return new RateLimit(limit, window);
    }

    private static String formatRateLimit(final RateLimit value) {
        return value.limit() + "/" + formatDuration(value.window());
    }

}
