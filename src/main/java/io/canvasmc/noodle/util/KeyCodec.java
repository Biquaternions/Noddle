package io.canvasmc.noodle.util;

import io.canvasmc.noodle.configuration.properties.NoodleProperties;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.OptionalLong;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.jspecify.annotations.NullMarked;
import org.springframework.stereotype.Component;

/**
 * Turns profile ids into the keys of public links and back.
 *
 * <p>Ids count up, so showing them would let anyone walk through every profile. The key is the id passed through a
 * secret permutation of the 48-bit numbers: a balanced Feistel network over two 24-bit halves with
 * {@link #ROUNDS} rounds, whose round function is HMAC-SHA256 of the round number and the half, keyed with the key
 * secret and cut to 24 bits. Being a permutation, two ids never share a key and no table of used keys is needed.</p>
 *
 * <p>Safe to use from several threads.</p>
 */
@Component
@NullMarked
public class KeyCodec {

    public static final int KEY_LENGTH = 9;
    /**
     * The largest id that has a key.
     */
    public static final long MAX_ID = (1L << 48) - 1;

    static final int ROUNDS = 10;

    private static final String ALGORITHM = "HmacSHA256";
    private static final int HALF_BITS = 24;
    private static final int HALF_MASK = (1 << HALF_BITS) - 1;

    private final SecretKeySpec secret;

    public KeyCodec(final NoodleProperties properties) {
        this.secret = new SecretKeySpec(properties.keySecret().getBytes(StandardCharsets.UTF_8), ALGORITHM);
        // fails the start right away if the algorithm or the key is unusable, not on the first upload
        this.newMac();
    }

    /**
     * @param id from 0 to {@link #MAX_ID}
     * @return exactly {@link #KEY_LENGTH} base62 characters
     * @throws IllegalArgumentException when the id is out of range
     */
    public String encode(final long id) {
        if (id < 0 || id > MAX_ID) {
            throw new IllegalArgumentException("The id must be between 0 and " + MAX_ID + ", got " + id);
        }
        final Mac mac = this.newMac();
        int left = (int) (id >>> HALF_BITS);
        int right = (int) (id & HALF_MASK);
        for (int round = 0; round < ROUNDS; round++) {
            final int next = left ^ round(mac, round, right);
            left = right;
            right = next;
        }
        return Base62.encode(join(left, right), KEY_LENGTH);
    }

    /**
     * @return the id, empty for anything {@link #encode} can't have produced: another length, a character outside
     *     base62, or a number above {@link #MAX_ID}
     */
    public OptionalLong decode(final String key) {
        if (key.length() != KEY_LENGTH) {
            return OptionalLong.empty();
        }
        final OptionalLong decoded = Base62.decode(key);
        // 62^9 is above 2^48, so some well-formed keys are outside the permutation
        if (decoded.isEmpty() || decoded.getAsLong() > MAX_ID) {
            return OptionalLong.empty();
        }
        final long value = decoded.getAsLong();
        final Mac mac = this.newMac();
        int left = (int) (value >>> HALF_BITS);
        int right = (int) (value & HALF_MASK);
        for (int round = ROUNDS - 1; round >= 0; round--) {
            final int previous = right ^ round(mac, round, left);
            right = left;
            left = previous;
        }
        return OptionalLong.of(join(left, right));
    }

    /**
     * A Mac is not thread-safe, so every call gets its own.
     */
    private Mac newMac() {
        try {
            final Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(this.secret);
            return mac;
        } catch (final GeneralSecurityException exception) {
            throw new IllegalStateException("Cannot create the key permutation", exception);
        }
    }

    /**
     * @return the first 24 bits of HMAC-SHA256 over the round number and the half
     */
    private static int round(final Mac mac, final int round, final int half) {
        final byte[] message = {(byte) round, (byte) (half >>> 16), (byte) (half >>> 8), (byte) half};
        final byte[] digest = mac.doFinal(message);
        return (digest[0] & 0xff) << 16 | (digest[1] & 0xff) << 8 | digest[2] & 0xff;
    }

    private static long join(final int left, final int right) {
        return (long) left << HALF_BITS | right;
    }

}
