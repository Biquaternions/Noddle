package io.canvasmc.noodle.settings;

import java.time.Duration;
import java.util.function.Function;
import org.jspecify.annotations.NullMarked;

/**
 * How a setting's value is written as text, in the database and in the admin panel.
 *
 * <p>The text forms:</p>
 * <ul>
 *     <li>{@link #BOOLEAN}: {@code true} or {@code false}</li>
 *     <li>{@link #POSITIVE_INT}, {@link #POSITIVE_LONG}: a decimal number of at least 1</li>
 *     <li>{@link #DURATION}: a whole number and a unit, {@code s}, {@code m}, {@code h} or {@code d}, like {@code 90s}
 *     or {@code 7d}. Positive. Formatted with the largest unit that divides it exactly</li>
 *     <li>{@link #RATE_LIMIT}: a count, a slash and a duration, like {@code 5/10m}</li>
 * </ul>
 */
@NullMarked
public interface SettingType<T> {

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
     * What the admin panel calls the type and picks its editor by: {@code boolean}, {@code integer}, {@code duration}
     * or {@code rate-limit}.
     */
    String name();

    /**
     * @param text surrounding whitespace is ignored
     * @return the value
     * @throws IllegalArgumentException when the text isn't a value of this type, with a message that can be shown to
     *                                  the admin who typed it
     */
    T parse(String text);

    /**
     * @return the text form, {@link #parse} reads it back to an equal value
     */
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

    /**
     * @param text     already stripped
     * @param max      the largest value accepted
     * @param expected what the text should have been, for the message
     */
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
        final String stripped = text.strip();
        final String expected = "a whole number and a unit (s, m, h or d), like 90s or 7d";
        if (stripped.isEmpty()) {
            throw new IllegalArgumentException("Expected " + expected + ", got ''");
        }
        final long unitSeconds = switch (stripped.charAt(stripped.length() - 1)) {
            case 's' -> 1L;
            case 'm' -> 60L;
            case 'h' -> 3_600L;
            case 'd' -> 86_400L;
            default -> throw new IllegalArgumentException("Expected " + expected + ", got '" + stripped + "'");
        };
        final String amount = stripped.substring(0, stripped.length() - 1);
        if (amount.isEmpty() || !amount.chars().allMatch((c) -> c >= '0' && c <= '9')) {
            throw new IllegalArgumentException("Expected " + expected + ", got '" + stripped + "'");
        }
        final long seconds;
        try {
            seconds = Math.multiplyExact(Long.parseLong(amount), unitSeconds);
        } catch (final NumberFormatException | ArithmeticException e) {
            throw new IllegalArgumentException("'" + stripped + "' is too long");
        }
        if (seconds < 1) {
            throw new IllegalArgumentException("The duration must be positive, got '" + stripped + "'");
        }
        return Duration.ofSeconds(seconds);
    }

    private static String formatDuration(final Duration value) {
        if (!value.isPositive() || value.getNano() != 0) {
            throw new IllegalArgumentException("Expected a positive whole number of seconds, got " + value);
        }
        final long seconds = value.getSeconds();
        if (seconds % 86_400L == 0) {
            return seconds / 86_400L + "d";
        }
        if (seconds % 3_600L == 0) {
            return seconds / 3_600L + "h";
        }
        if (seconds % 60L == 0) {
            return seconds / 60L + "m";
        }
        return seconds + "s";
    }

    private static RateLimit parseRateLimit(final String text) {
        final String stripped = text.strip();
        final int slash = stripped.indexOf('/');
        if (slash < 0 || stripped.indexOf('/', slash + 1) >= 0) {
            throw new IllegalArgumentException(
                    "Expected a count, a slash and a duration, like 5/10m, got '" + stripped + "'"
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
