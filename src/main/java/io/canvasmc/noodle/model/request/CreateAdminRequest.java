package io.canvasmc.noodle.model.request;

import io.canvasmc.noodle.security.authorization.Permission;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Set;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record CreateAdminRequest(
        @NotBlank @Size(max = 64) @Pattern(regexp = "[A-Za-z0-9_.-]+") String username,
        @NotBlank @Size(min = 12, max = 128) String password,
        @NotNull Set<Permission> permissions
) {
}
