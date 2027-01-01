package io.canvasmc.noodle.model.response;

import java.time.Instant;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public record IpBlockResponse(
        long id,
        String network,
        @Nullable String reason,
        Instant createdAt,
        @Nullable Instant expiresAt
) {
}
