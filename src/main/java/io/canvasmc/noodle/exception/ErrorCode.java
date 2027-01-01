package io.canvasmc.noodle.exception;

import java.util.Locale;
import org.jspecify.annotations.NullMarked;
import org.springframework.http.HttpStatus;

/**
 * Every error the API answers with.
 */
@NullMarked
public enum ErrorCode {

    INVALID_REQUEST(HttpStatus.BAD_REQUEST),
    NOT_FOUND(HttpStatus.NOT_FOUND),
    INVALID_REPORT(HttpStatus.BAD_REQUEST),
    LENGTH_REQUIRED(HttpStatus.LENGTH_REQUIRED),
    TOO_LARGE(HttpStatus.CONTENT_TOO_LARGE),
    UPLOADS_DISABLED(HttpStatus.FORBIDDEN),
    IP_BLOCKED(HttpStatus.FORBIDDEN),
    RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS),
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED),
    FORBIDDEN(HttpStatus.FORBIDDEN),
    INVALID_TOKEN(HttpStatus.UNAUTHORIZED),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED),
    ACCOUNT_DISABLED(HttpStatus.FORBIDDEN),
    TOKEN_LIMIT(HttpStatus.CONFLICT),
    USERNAME_TAKEN(HttpStatus.CONFLICT),
    UNKNOWN_SETTING(HttpStatus.BAD_REQUEST),
    INVALID_SETTING(HttpStatus.BAD_REQUEST),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR);

    private final HttpStatus status;
    private final String code;

    ErrorCode(final HttpStatus status) {
        this.status = status;
        this.code = this.name().toLowerCase(Locale.ROOT);
    }

    public HttpStatus status() {
        return this.status;
    }

    /**
     * @return the constant's name in lower case, like {@code invalid_request}
     */
    public String code() {
        return this.code;
    }

}
