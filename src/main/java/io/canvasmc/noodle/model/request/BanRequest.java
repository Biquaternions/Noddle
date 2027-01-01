package io.canvasmc.noodle.model.request;

import jakarta.validation.constraints.Size;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public record BanRequest(
        @Nullable @Size(max = 255) String reason,
        boolean deleteProfiles
) {
}
