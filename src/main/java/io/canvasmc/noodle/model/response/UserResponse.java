package io.canvasmc.noodle.model.response;

import java.time.Instant;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * @param status {@code active}, {@code deactivated} or {@code banned}
 */
@NullMarked
public record UserResponse(
        long id,
        long githubId,
        String login,
        @Nullable String avatarUrl,
        String status,
        Instant statusChangedAt,
        @Nullable String statusReason,
        Instant createdAt,
        @Nullable Instant lastLoginAt
) {
}
