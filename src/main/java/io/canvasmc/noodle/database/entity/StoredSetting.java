package io.canvasmc.noodle.database.entity;

import org.jspecify.annotations.NullMarked;

/**
 * A row of the settings table.
 *
 * @param value in the text form of the setting's type
 */
@NullMarked
public record StoredSetting(String key, String value) {
}
