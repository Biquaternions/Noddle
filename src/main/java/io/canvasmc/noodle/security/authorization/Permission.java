package io.canvasmc.noodle.security.authorization;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Locale;
import org.jspecify.annotations.NullMarked;

@NullMarked
public enum Permission {

    METRICS_VIEW,
    PROFILES_DELETE,
    USERS_MANAGE,
    IP_BLOCKS_MANAGE,
    SETTINGS_EDIT,
    ADMINS_MANAGE;

    @JsonValue
    public String code() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    @JsonCreator
    public static Permission of(final String code) throws IllegalArgumentException {
        return valueOf(code.toUpperCase(Locale.ROOT));
    }

}
