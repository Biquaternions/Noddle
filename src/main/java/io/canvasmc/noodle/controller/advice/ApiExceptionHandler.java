package io.canvasmc.noodle.controller.advice;

import io.canvasmc.noodle.exception.ApiException;
import io.canvasmc.noodle.exception.ErrorCode;
import io.canvasmc.noodle.model.response.ErrorResponse;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

/**
 * Turns what the controllers throw into the error body of the API.
 */
@RestControllerAdvice
@NullMarked
public class ApiExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(ApiExceptionHandler.class);
    private static final String INTERNAL_ERROR_MESSAGE = "An internal error occurred";

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorResponse> api(final ApiException exception) {
        final ErrorCode code = exception.code();
        return ResponseEntity.status(code.status()).body(new ErrorResponse(code.code(), exception.getMessage()));
    }

    /**
     * What Spring itself rejects: unknown paths, unsupported methods, unreadable bodies, failed validation. The status
     * is kept. 404 answers with {@code not_found}, 500 and above with {@code internal_error}, every other status with
     * {@code invalid_request}. Nothing of the exception beyond its reason reaches the client.
     */
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErrorResponse> status(final ResponseStatusException exception) {
        final HttpStatusCode status = exception.getStatusCode();
        final ErrorCode code;
        if (status.value() == HttpStatus.NOT_FOUND.value()) {
            code = ErrorCode.NOT_FOUND;
        } else if (status.value() >= 500) {
            code = ErrorCode.INTERNAL_ERROR;
        } else {
            code = ErrorCode.INVALID_REQUEST;
        }
        final String reason = exception.getReason();
        final String message = reason == null || reason.isBlank() ? reasonPhrase(status) : reason;
        // Keeps headers such as Allow on a 405.
        return ResponseEntity.status(status).headers(exception.getHeaders()).body(new ErrorResponse(code.code(), message));
    }

    /**
     * Anything else is a bug: logged with its stack trace, answered with {@code internal_error} and a fixed message.
     */
    @ExceptionHandler(Throwable.class)
    public ResponseEntity<ErrorResponse> unexpected(final Throwable thrown) {
        LOGGER.error("Unexpected exception while handling a request", thrown);
        final ErrorCode code = ErrorCode.INTERNAL_ERROR;
        return ResponseEntity.status(code.status()).body(new ErrorResponse(code.code(), INTERNAL_ERROR_MESSAGE));
    }

    private static String reasonPhrase(final HttpStatusCode status) {
        final HttpStatus known = HttpStatus.resolve(status.value());
        return known == null ? "Status " + status.value() : known.getReasonPhrase();
    }

}
