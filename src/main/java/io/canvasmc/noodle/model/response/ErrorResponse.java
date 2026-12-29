package io.canvasmc.noodle.model.response;

import org.jspecify.annotations.NullMarked;

/**
 * The body of every failed request.
 *
 * @param error   a stable code, see {@link io.canvasmc.noodle.exception.ErrorCode#code()}
 * @param message for people
 */
@NullMarked
public record ErrorResponse(String error, String message) {
}
