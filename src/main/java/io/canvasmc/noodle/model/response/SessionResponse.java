package io.canvasmc.noodle.model.response;

import io.canvasmc.noodle.security.authorization.Permission;
import java.util.Set;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public record SessionResponse(
        String kind,
        String login,
        @Nullable String avatarUrl,
        Set<Permission> permissions
) {
}
