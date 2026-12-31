package io.canvasmc.noodle.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.InputStream;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * What every storage has to do, run against each of them.
 */
abstract class ProfileStorageContract {

    // a storage that is initialized and empty
    abstract ProfileStorage storage();

    private static byte[] bytes(final int length, final long seed) {
        final byte[] out = new byte[length];
        new Random(seed).nextBytes(out);
        return out;
    }

    private byte[] read(final long id) throws IOException {
        try (InputStream in = this.storage().get(id).getInputStream()) {
            return in.readAllBytes();
        }
    }

    @Test
    void aBlobComesBackAsItWent() throws IOException {
        final byte[] blob = bytes(3 * 1024 * 1024 + 123, 1L);

        this.storage().put(300L, blob);

        assertThat(this.read(300L)).isEqualTo(blob);
    }

    @Test
    void puttingAgainReplaces() throws IOException {
        this.storage().put(7L, bytes(50_000, 2L));
        final byte[] second = bytes(20_000, 3L);

        this.storage().put(7L, second);

        assertThat(this.read(7L)).isEqualTo(second);
    }

    // by get itself and not by the first read: a download has to become a 404 before its answer has started
    @Test
    void aMissingBlobIsReportedWhenItIsOpened() {
        assertThatThrownBy(() -> this.storage().get(404L))
                .isInstanceOfSatisfying(MissingBlobException.class, (thrown) -> assertThat(thrown.id()).isEqualTo(404L));
    }

    @Test
    void aDeletedBlobIsGoneAndDeletingTwiceIsFine() {
        this.storage().put(9L, bytes(1000, 4L));

        this.storage().delete(9L);
        this.storage().delete(9L);

        assertThatThrownBy(() -> this.storage().get(9L)).isInstanceOf(MissingBlobException.class);
    }

}
