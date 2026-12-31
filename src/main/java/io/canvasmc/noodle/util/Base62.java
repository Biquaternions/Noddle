package io.canvasmc.noodle.util;

import java.util.OptionalLong;
import org.jspecify.annotations.NullMarked;

/**
 * Non-negative numbers in the digits {@code 0-9A-Za-z}, most significant first.
 */
@NullMarked
public final class Base62 {

    private static final String ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
    private static final int BASE = ALPHABET.length();

    private Base62() {
    }

    /**
     * @param value not negative
     * @param width the exact length of the result, padded on the left with {@code 0}
     * @throws IllegalArgumentException when the value is negative or needs more than {@code width} digits
     */
    public static String encode(final long value, final int width) {
        if (value < 0) {
            throw new IllegalArgumentException("The value must not be negative, got " + value);
        }
        if (width < 0) {
            throw new IllegalArgumentException("The width must not be negative, got " + width);
        }
        final char[] digits = new char[width];
        long remaining = value;
        for (int index = width - 1; index >= 0; index--) {
            digits[index] = ALPHABET.charAt((int) (remaining % BASE));
            remaining /= BASE;
        }
        if (remaining != 0) {
            throw new IllegalArgumentException(value + " needs more than " + width + " base62 digits");
        }
        return new String(digits);
    }

    /**
     * @return the number, empty when the text is empty, has a character outside the alphabet or overflows a long
     */
    public static OptionalLong decode(final String text) {
        if (text.isEmpty()) {
            return OptionalLong.empty();
        }
        long value = 0;
        for (int index = 0; index < text.length(); index++) {
            final int digit = digit(text.charAt(index));
            if (digit < 0 || value > (Long.MAX_VALUE - digit) / BASE) {
                return OptionalLong.empty();
            }
            value = value * BASE + digit;
        }
        return OptionalLong.of(value);
    }

    /**
     * @return the value of the digit, -1 for a character outside the alphabet
     */
    private static int digit(final char character) {
        if (character >= '0' && character <= '9') {
            return character - '0';
        }
        if (character >= 'A' && character <= 'Z') {
            return character - 'A' + 10;
        }
        if (character >= 'a' && character <= 'z') {
            return character - 'a' + 36;
        }
        return -1;
    }

}
