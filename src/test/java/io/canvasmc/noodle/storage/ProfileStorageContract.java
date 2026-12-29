package io.canvasmc.noodle.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import reactor.core.publisher.Flux;

/**
 * What every storage has to do, run against each of them.
 */
abstract class ProfileStorageContract {

    private static final Duration TIMEOUT = Duration.ofMinutes(1);

    // a storage that is initialized and empty
    abstract ProfileStorage storage();

    private static byte[] bytes(final int length, final long seed) {
        final byte[] out = new byte[length];
        new Random(seed).nextBytes(out);
        return out;
    }

    // in uneven pieces, like a request body arrives
    private static Flux<DataBuffer> buffers(final byte[] bytes) {
        final List<DataBuffer> out = new ArrayList<>();
        final int[] sizes = {1, 4096, 37, 65536, 8191};
        for (int offset = 0, piece = 0; offset < bytes.length; piece++) {
            final int size = Math.min(sizes[piece % sizes.length], bytes.length - offset);
            out.add(DefaultDataBufferFactory.sharedInstance.wrap(java.nio.ByteBuffer.wrap(bytes, offset, size)));
            offset += size;
        }

        return Flux.fromIterable(out);
    }

    private byte[] read(final long id) {
        final DataBuffer joined = DataBufferUtils.join(this.storage().get(id)).block(TIMEOUT);
        assertThat(joined).isNotNull();
        final byte[] out = new byte[joined.readableByteCount()];
        joined.read(out);
        DataBufferUtils.release(joined);
        return out;
    }

    @Test
    void aBlobComesBackAsItWent() {
        final byte[] blob = bytes(3 * 1024 * 1024 + 123, 1L);

        this.storage().put(300L, buffers(blob), blob.length).block(TIMEOUT);

        assertThat(this.read(300L)).isEqualTo(blob);
    }

    @Test
    void puttingAgainReplaces() {
        final byte[] first = bytes(50_000, 2L);
        final byte[] second = bytes(20_000, 3L);

        this.storage().put(7L, buffers(first), first.length).block(TIMEOUT);
        this.storage().put(7L, buffers(second), second.length).block(TIMEOUT);

        assertThat(this.read(7L)).isEqualTo(second);
    }

    @Test
    void aMissingBlobIsReportedAsMissing() {
        assertThatThrownBy(() -> this.storage().get(404L).blockLast(TIMEOUT))
                .isInstanceOfSatisfying(MissingBlobException.class, (thrown) -> assertThat(thrown.id()).isEqualTo(404L));
    }

    @Test
    void aDeletedBlobIsGoneAndDeletingTwiceIsFine() {
        final byte[] blob = bytes(1000, 4L);
        this.storage().put(9L, buffers(blob), blob.length).block(TIMEOUT);

        this.storage().delete(9L).block(TIMEOUT);
        this.storage().delete(9L).block(TIMEOUT);

        assertThatThrownBy(() -> this.storage().get(9L).blockLast(TIMEOUT)).isInstanceOf(MissingBlobException.class);
    }

    // an upload that breaks off must not leave half a profile behind, nor take the place of a whole one
    @Test
    void aBrokenWriteLeavesWhatWasThere() {
        final byte[] whole = bytes(40_000, 5L);
        this.storage().put(11L, buffers(whole), whole.length).block(TIMEOUT);

        final byte[] partial = bytes(10_000, 6L);
        final Flux<DataBuffer> breaking = buffers(partial).concatWith(Flux.error(new IllegalStateException("connection lost")));
        assertThatThrownBy(() -> this.storage().put(11L, breaking, 40_000L).block(TIMEOUT)).isNotNull();
        assertThatThrownBy(() -> this.storage().put(12L, breaking, 40_000L).block(TIMEOUT)).isNotNull();

        assertThat(this.read(11L)).isEqualTo(whole);
        assertThatThrownBy(() -> this.storage().get(12L).blockLast(TIMEOUT)).isInstanceOf(MissingBlobException.class);
    }

    @Test
    void fewerBytesThanDeclaredFailsTheWrite() {
        final byte[] blob = bytes(10_000, 7L);

        assertThatThrownBy(() -> this.storage().put(13L, buffers(blob), blob.length + 1L).block(TIMEOUT)).isNotNull();

        assertThatThrownBy(() -> this.storage().get(13L).blockLast(TIMEOUT)).isInstanceOf(MissingBlobException.class);
    }

}
