package io.canvasmc.noodle.model.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record CreateTokenRequest(
        @NotBlank @Size(max = 64) String name
) {
}
