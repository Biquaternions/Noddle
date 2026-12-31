package io.canvasmc.noodle.exception;

import java.time.Duration;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class RateLimitedException extends ApiException {

    private final Duration retryAfter;

    public RateLimitedException(final Duration retryAfter) {
        super(ErrorCode.RATE_LIMITED, "Too many requests, try again later");
        this.retryAfter = retryAfter;
    }

    public Duration retryAfter() {
        return this.retryAfter;
    }

}
