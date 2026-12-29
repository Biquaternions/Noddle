package io.canvasmc.noodle.storage;

import org.jspecify.annotations.NullMarked;

/**
 * Nothing is stored under a profile id.
 */
@NullMarked
public final class MissingBlobException extends RuntimeException {

    private final long id;

    public MissingBlobException(final long id) {
        super("No blob is stored for profile " + id);
        this.id = id;
    }

    public long id() {
        return this.id;
    }

}
