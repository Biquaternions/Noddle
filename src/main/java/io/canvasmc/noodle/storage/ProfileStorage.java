package io.canvasmc.noodle.storage;

import org.jspecify.annotations.NullMarked;
import org.springframework.core.io.buffer.DataBuffer;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Keeps the bytes of uploaded profiles, addressed by the profile id. The bytes are opaque here.
 */
@NullMarked
public interface ProfileStorage {

    /**
     * The value written to {@code profiles.storage} for blobs held here, at most 8 characters.
     */
    String name();

    /**
     * Makes the storage usable, creating what is missing. Runs once at startup.
     *
     * @return completes when ready, fails when the storage can't be used
     */
    Mono<Void> initialize();

    /**
     * Stores a blob, replacing one already stored under the id. Nothing is readable under the id unless this
     * completes.
     *
     * <p>Every buffer of {@code content} is released by the storage, whether the write succeeds or not.</p>
     *
     * @param content the bytes, exactly {@code length} of them; the caller checks that, a mismatch fails the write
     * @param length  the number of bytes {@code content} emits
     */
    Mono<Void> put(long id, Flux<DataBuffer> content, long length);

    /**
     * Reads a blob. The subscriber releases the buffers.
     *
     * @return the bytes; fails with {@link MissingBlobException} when nothing is stored under the id
     */
    Flux<DataBuffer> get(long id);

    /**
     * Deletes a blob. Deleting one that doesn't exist succeeds.
     */
    Mono<Void> delete(long id);

}
