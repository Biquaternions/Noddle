package io.canvasmc.noodle.controller.advice;

import io.canvasmc.noodle.exception.ApiException;
import io.canvasmc.noodle.exception.ErrorCode;
import io.canvasmc.noodle.exception.RateLimitedException;
import io.canvasmc.noodle.model.response.ErrorResponse;
import io.canvasmc.noodle.service.StatsService;
import io.canvasmc.noodle.types.Metric;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
@NullMarked
@RequiredArgsConstructor
public class ApiExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(ApiExceptionHandler.class);
    private static final String INTERNAL_ERROR_MESSAGE = "An internal error occurred";

    private final StatsService stats;

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorResponse> api(final ApiException exception) {
        final ErrorCode code = exception.code();
        this.stats.count(Metric.REJECTIONS, code.code(), 1);
        final ResponseEntity.BodyBuilder response = ResponseEntity.status(code.status());
        if (exception instanceof final RateLimitedException limited) {
            final long seconds = Math.max(1, limited.retryAfter().toSeconds());
            response.header(HttpHeaders.RETRY_AFTER, Long.toString(seconds));
        }
        return response.body(new ErrorResponse(code.code(), exception.getMessage()));
    }

    /**
     * What Spring rejects keeps its status and headers. Anything else is a bug.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> other(final Exception exception) {
        if (exception instanceof final org.springframework.web.ErrorResponse rejected) {
            final HttpStatusCode status = rejected.getStatusCode();
            final ErrorCode code;
            if (status.value() == HttpStatus.NOT_FOUND.value()) {
                code = ErrorCode.NOT_FOUND;
            } else if (status.value() >= 500) {
                code = ErrorCode.INTERNAL_ERROR;
            } else {
                code = ErrorCode.INVALID_REQUEST;
            }
            return ResponseEntity.status(status)
                    .headers(rejected.getHeaders())
                    .body(new ErrorResponse(code.code(), reasonPhrase(status)));
        }
        LOGGER.error("Unexpected exception while handling a request", exception);
        final ErrorCode code = ErrorCode.INTERNAL_ERROR;
        return ResponseEntity.status(code.status()).body(new ErrorResponse(code.code(), INTERNAL_ERROR_MESSAGE));
    }

    private static String reasonPhrase(final HttpStatusCode status) {
        final HttpStatus known = HttpStatus.resolve(status.value());
        return known == null ? "Status " + status.value() : known.getReasonPhrase();
    }

}
