package io.canvasmc.noodle.storage;

import org.jetbrains.annotations.Blocking;
import org.jspecify.annotations.NullMarked;
import org.springframework.core.io.Resource;

/**
 * Keeps the bytes of uploaded profiles, addressed by the profile id.
 */
@NullMarked
public interface ProfileStorage {

    StorageType type();

    /**
     * Runs once at startup.
     */
    @Blocking
    void initialize() throws IllegalStateException;

    /**
     * Replaces a blob already stored under the id.
     */
    @Blocking
    void put(long id, byte[] content);

    /**
     * @return to be read once and closed by the caller
     */
    @Blocking
    Resource get(long id) throws MissingBlobException;

    /**
     * Deleting a blob that doesn't exist succeeds.
     */
    @Blocking
    void delete(long id);

}
