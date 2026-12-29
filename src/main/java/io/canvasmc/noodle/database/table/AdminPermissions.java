package io.canvasmc.noodle.database.table;

import org.jooq.Record;
import org.jooq.TableField;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;
import org.jooq.impl.TableImpl;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class AdminPermissions extends TableImpl<Record> {

    // on (admin_id, permission)
    public static final String PRIMARY_KEY = "noodle_admin_permissions_pk";
    // on delete cascade
    public static final String ADMIN_FOREIGN_KEY = "noodle_admin_permissions_admin_fk";

    public final TableField<Record, Long> ADMIN_ID = this.createField(DSL.name("admin_id"), SQLDataType.BIGINT.nullable(false));
    // the name of a Permission constant
    public final TableField<Record, String> PERMISSION = this.createField(DSL.name("permission"), SQLDataType.VARCHAR(32).nullable(false));

    AdminPermissions() {
        super(DSL.name("noodle_admin_permissions"));
    }

}
