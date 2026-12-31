package io.canvasmc.noodle.database.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.time.LocalDate;
import org.jspecify.annotations.NullMarked;

/**
 * @param day       in UTC
 * @param metric    what is counted, like {@code uploads}
 * @param dimension what the count is split by, like the platform name; empty for a metric that isn't split
 */
@Embeddable
@NullMarked
public record DailyStatId(
        @Column(nullable = false) LocalDate day,
        @Column(nullable = false, length = 32) String metric,
        @Column(nullable = false, length = 64) String dimension
) {
}
