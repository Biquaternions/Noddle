package io.canvasmc.noodle.model.response;

import io.canvasmc.noodle.security.authorization.Permission;
import java.time.Instant;
import java.util.Set;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * @param permissions every permission for the root admin
 */
@NullMarked
public record AdminResponse(
        long id,
        String username,
        boolean root,
        boolean enabled,
        Set<Permission> permissions,
        Instant createdAt,
        @Nullable Instant lastLoginAt
) {
}
