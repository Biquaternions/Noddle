package io.canvasmc.noodle.model.response;

import java.time.Instant;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public record AccountResponse(
        String login,
        @Nullable String avatarUrl,
        Instant createdAt
) {
}
