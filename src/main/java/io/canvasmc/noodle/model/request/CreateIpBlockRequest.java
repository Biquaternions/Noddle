package io.canvasmc.noodle.model.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * @param network   an address or a CIDR range
 * @param expiresAt null for a block without an end
 */
@NullMarked
public record CreateIpBlockRequest(
        @NotBlank @Size(max = 64) String network,
        @Nullable @Size(max = 255) String reason,
        @Nullable Instant expiresAt
) {
}
