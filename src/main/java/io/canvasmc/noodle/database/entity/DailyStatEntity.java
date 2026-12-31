package io.canvasmc.noodle.database.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.jspecify.annotations.NullMarked;

/**
 * One counter of one day.
 */
@Entity
@Table(name = "noodle_stats_daily")
@Getter
@Setter
@NoArgsConstructor
@NullMarked
public class DailyStatEntity {

    @EmbeddedId
    private DailyStatId id;

    @Column(nullable = false)
    private long value;

}
