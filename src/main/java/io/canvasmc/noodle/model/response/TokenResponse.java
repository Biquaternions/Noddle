package io.canvasmc.noodle.model.response;

import java.time.Instant;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public record TokenResponse(
        long id,
        String name,
        String hint,
        Instant createdAt,
        @Nullable Instant lastUsedAt
) {
}
