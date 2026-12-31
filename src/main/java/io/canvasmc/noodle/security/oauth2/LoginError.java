package io.canvasmc.noodle.security.oauth2;

import java.util.Locale;
import org.jspecify.annotations.NullMarked;

/**
 * Why a login was refused, as the viewer is told in {@code ?error=}.
 */
@NullMarked
public enum LoginError {

    LOGIN_FAILED,
    ACCOUNT_BANNED;

    public String code() {
        return this.name().toLowerCase(Locale.ROOT);
    }

}
