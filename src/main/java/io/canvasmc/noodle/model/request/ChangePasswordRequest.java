package io.canvasmc.noodle.model.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record ChangePasswordRequest(
        @NotBlank @Size(max = 128) String current,
        @NotBlank @Size(min = 12, max = 128) String replacement
) {
}
