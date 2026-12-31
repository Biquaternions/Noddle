package io.canvasmc.noodle.settings;

import java.time.Duration;
import org.jspecify.annotations.NullMarked;

/**
 * At most {@code limit} uses per {@code window}.
 */
@NullMarked
public record RateLimit(int limit, Duration window) {

    public RateLimit {
        if (limit < 1) {
            throw new IllegalArgumentException("The limit must be at least 1, got " + limit);
        }

        if (!window.isPositive()) {
            throw new IllegalArgumentException("The window must be positive, got " + window);
        }
    }

}
