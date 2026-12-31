package io.canvasmc.noodle.model.response;

import java.time.Instant;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record CreatedTokenResponse(
        long id,
        String name,
        String hint,
        Instant createdAt,
        String token
) {
}
