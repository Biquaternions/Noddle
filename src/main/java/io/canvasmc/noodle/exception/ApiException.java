package io.canvasmc.noodle.exception;

import org.jspecify.annotations.NullMarked;

/**
 * A failure the client is told about, as the status and body of its {@link ErrorCode}.
 */
@NullMarked
public class ApiException extends RuntimeException {

    private final ErrorCode code;

    /**
     * @param message shown to the client, so nothing internal goes in it
     */
    public ApiException(final ErrorCode code, final String message) {
        super(message);
        this.code = code;
    }

    public ErrorCode code() {
        return this.code;
    }

}
