package io.canvasmc.noodle.model.response;

import org.jspecify.annotations.NullMarked;

/**
 * @param type {@code boolean}, {@code integer}, {@code duration} (seconds) or {@code rate-limit}
 *             ({@code count/seconds})
 */
@NullMarked
public record SettingResponse(
        String key,
        String type,
        String value,
        String defaultValue,
        String description
) {
}
