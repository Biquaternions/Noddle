package io.canvasmc.noodle.model.request;

import io.canvasmc.noodle.security.authorization.Permission;
import java.util.Set;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * A null field keeps its value.
 */
@NullMarked
public record UpdateAdminRequest(
        @Nullable Set<Permission> permissions,
        @Nullable Boolean enabled
) {
}
