package io.canvasmc.noodle.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.canvasmc.noodle.configuration.properties.NoodleProperties;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class KeyCodecTest {

    private static final String VIEWER = "https://viewer.test";

    private final KeyCodec codec = codec("a-secret-that-is-long-enough-0123456789");

    private static KeyCodec codec(final String secret) {
        return new KeyCodec(new NoodleProperties(secret, VIEWER));
    }

    // a link must lead back to the profile it was made for, over the whole id range and at the edges of both halves
    @Test
    void everyIdComesBackFromItsKey() {
        final Random random = new Random(42);
        final long[] edges = {0, 1, 2, (1L << 24) - 1, 1L << 24, (1L << 24) + 1, 1L << 47, KeyCodec.MAX_ID - 1, KeyCodec.MAX_ID};

        for (int i = 0; i < 2000 + edges.length; i++) {
            final long id = i < edges.length ? edges[i] : random.nextLong(KeyCodec.MAX_ID + 1);
            final String key = this.codec.encode(id);

            assertThat(key).as("key of %d", id).matches("[0-9A-Za-z]{9}");
            assertThat(this.codec.decode(key)).as("id of %s", key).hasValue(id);
        }
    }

    // ids are handed out in order, two of them sharing a key would make one profile unreachable
    @Test
    void consecutiveIdsNeverShareAKey() {
        final Set<String> keys = new HashSet<>();
        for (long id = 0; id < 20_000; id++) {
            keys.add(this.codec.encode(id));
        }

        assertThat(keys).hasSize(20_000);
    }

    // decode is the inverse over all 48-bit numbers, not only over keys that were handed out: any well-formed key
    // below the limit names exactly one id, and that id encodes back to it
    @Test
    void everyNumberBelowTheLimitIsTheKeyOfExactlyOneId() {
        final Random random = new Random(7);
        for (int i = 0; i < 2000; i++) {
            final String key = Base62.encode(random.nextLong(KeyCodec.MAX_ID + 1), KeyCodec.KEY_LENGTH);

            final long id = this.codec.decode(key).orElseThrow();
            assertThat(id).isBetween(0L, KeyCodec.MAX_ID);
            assertThat(this.codec.encode(id)).isEqualTo(key);
        }
    }

    // without the secret the keys can't be predicted: another secret gives another order
    @Test
    void theKeysDependOnTheSecret() {
        final KeyCodec other = codec("another-secret-that-is-long-enough-012345");

        int same = 0;
        for (long id = 0; id < 100; id++) {
            if (this.codec.encode(id).equals(other.encode(id))) {
                same++;
            }
        }
        assertThat(same).isZero();
    }

    // a restart must not change the links
    @Test
    void theSameSecretGivesTheSameKeys() {
        final KeyCodec again = codec("a-secret-that-is-long-enough-0123456789");

        assertThat(again.encode(123_456_789L)).isEqualTo(this.codec.encode(123_456_789L));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "abc",
            "abcdefgh",
            "abcdefghij",
            "abc-efghi",
            "abc efghi",
            "abcdefghé",
            // nine digits, but above 2^48
            "zzzzzzzzz"
    })
    void whatIsNotAKeyDecodesToNothing(final String key) {
        assertThat(this.codec.decode(key)).isEmpty();
    }

    @Test
    void idsOutsideTheRangeHaveNoKey() {
        assertThatThrownBy(() -> this.codec.encode(-1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> this.codec.encode(KeyCodec.MAX_ID + 1)).isInstanceOf(IllegalArgumentException.class);
    }

}
