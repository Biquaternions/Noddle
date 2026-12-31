package io.canvasmc.noodle.settings;

import org.jspecify.annotations.NullMarked;

/**
 * @param defaultValue used while the key has no row
 */
@NullMarked
public record Setting<T>(String key, SettingType<T> type, T defaultValue, String description) {
}
