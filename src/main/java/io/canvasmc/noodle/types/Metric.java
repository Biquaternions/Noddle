package io.canvasmc.noodle.types;

import java.util.Locale;
import org.jspecify.annotations.NullMarked;

@NullMarked
public enum Metric {

    UPLOADS,
    UPLOAD_BYTES,
    VIEWS,
    REJECTIONS,
    UPLOADS_BY_PLATFORM,
    UPLOADS_BY_MINECRAFT,
    LOGINS,
    SIGNUPS;

    public String code() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    public static Metric of(final String code) throws IllegalArgumentException {
        return valueOf(code.toUpperCase(Locale.ROOT));
    }

}
