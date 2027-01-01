package io.canvasmc.noodle.types;

import java.time.LocalDate;
import org.jspecify.annotations.NullMarked;

/**
 * @param dimension empty for a metric that isn't split
 */
@NullMarked
public record SeriesPoint(LocalDate day, String dimension, long value) {
}
