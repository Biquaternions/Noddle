package io.canvasmc.noodle.model.response;

import org.jspecify.annotations.NullMarked;

/**
 * @param error see {@link io.canvasmc.noodle.exception.ErrorCode#code()}
 */
@NullMarked
public record ErrorResponse(String error, String message) {
}
