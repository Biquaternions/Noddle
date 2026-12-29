package io.canvasmc.noodle.database.table;

import java.time.LocalDate;
import org.jooq.Record;
import org.jooq.TableField;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;
import org.jooq.impl.TableImpl;
import org.jspecify.annotations.NullMarked;

/**
 * Usage counters per UTC day. Kept apart from the profiles so the history survives their expiry.
 */
@NullMarked
public final class StatsDaily extends TableImpl<Record> {

    // on (day, metric, dimension)
    public static final String PRIMARY_KEY = "noodle_stats_daily_pk";

    public final TableField<Record, LocalDate> DAY = this.createField(DSL.name("day"), SQLDataType.LOCALDATE.nullable(false));
    public final TableField<Record, String> METRIC = this.createField(DSL.name("metric"), SQLDataType.VARCHAR(32).nullable(false));
    // empty for metrics without one
    public final TableField<Record, String> DIMENSION = this.createField(DSL.name("dimension"), SQLDataType.VARCHAR(64).nullable(false));
    public final TableField<Record, Long> VALUE = this.createField(DSL.name("value"), SQLDataType.BIGINT.nullable(false));

    StatsDaily() {
        super(DSL.name("noodle_stats_daily"));
    }

}
