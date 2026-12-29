package io.canvasmc.noodle.settings;

import org.jspecify.annotations.NullMarked;

/**
 * One remotely editable setting.
 *
 * @param key          its key in the settings table and the admin API
 * @param defaultValue used while the key has no row
 * @param description  one sentence for the admin panel
 */
@NullMarked
public record Setting<T>(String key, SettingType<T> type, T defaultValue, String description) {
}
