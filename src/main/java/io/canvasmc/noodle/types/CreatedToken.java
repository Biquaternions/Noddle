package io.canvasmc.noodle.types;

import io.canvasmc.noodle.database.entity.ApiTokenEntity;
import org.jspecify.annotations.NullMarked;

/**
 * @param secret the token itself, which is not stored and can't be shown again
 */
@NullMarked
public record CreatedToken(ApiTokenEntity token, String secret) {
}
