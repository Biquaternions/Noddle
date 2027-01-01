package io.canvasmc.noodle.model.response;

import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public record AdminProfilePageResponse(
        List<AdminProfileResponse> profiles,
        @Nullable String nextCursor
) {
}
