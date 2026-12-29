package io.canvasmc.noodle.database.table;

import java.time.Instant;
import org.jooq.Record;
import org.jooq.TableField;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;
import org.jooq.impl.TableImpl;
import org.jspecify.annotations.NullMarked;

/**
 * The remotely editable configuration. Only keys that were changed have a row, the rest use their default.
 */
@NullMarked
public final class Settings extends TableImpl<Record> {

    public static final String PRIMARY_KEY = "noodle_settings_pk";
    public static final String UPDATED_BY_FOREIGN_KEY = "noodle_settings_updated_by_fk";

    public final TableField<Record, String> KEY = this.createField(DSL.name("key"), SQLDataType.VARCHAR(64).nullable(false));
    // the value in the text form of its setting type
    public final TableField<Record, String> VALUE = this.createField(DSL.name("value"), SQLDataType.CLOB.nullable(false));
    public final TableField<Record, Instant> UPDATED_AT = this.createField(DSL.name("updated_at"), SQLDataType.INSTANT.nullable(false));
    // admins.id, set null when that admin is deleted
    public final TableField<Record, Long> UPDATED_BY = this.createField(DSL.name("updated_by"), SQLDataType.BIGINT.nullable(true));

    Settings() {
        super(DSL.name("noodle_settings"));
    }

}
