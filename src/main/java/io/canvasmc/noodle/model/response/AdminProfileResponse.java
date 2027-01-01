package io.canvasmc.noodle.model.response;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * @param userId null for an anonymous upload
 */
@NullMarked
public record AdminProfileResponse(
        ProfileResponse profile,
        @Nullable Long userId,
        @Nullable String uploaderIp
) {
}
