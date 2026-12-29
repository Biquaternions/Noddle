package io.canvasmc.noodle.database.table;

import java.time.Instant;
import org.jooq.Record;
import org.jooq.TableField;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;
import org.jooq.impl.TableImpl;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class Admins extends TableImpl<Record> {

    public static final String PRIMARY_KEY = "noodle_admins_pk";
    public static final String USERNAME_UNIQUE = "noodle_admins_username_uq";
    public static final String CREATED_BY_FOREIGN_KEY = "noodle_admins_created_by_fk";

    public final TableField<Record, Long> ID = this.createField(DSL.name("id"), SQLDataType.BIGINT.nullable(false).generatedByDefaultAsIdentity());
    // stored in lower case
    public final TableField<Record, String> USERNAME = this.createField(DSL.name("username"), SQLDataType.VARCHAR(64).nullable(false));
    // argon2 encoded hash
    public final TableField<Record, String> PASSWORD_HASH = this.createField(DSL.name("password_hash"), SQLDataType.VARCHAR(255).nullable(false));
    // the bootstrap admin: holds every permission, can't be deleted or demoted
    public final TableField<Record, Boolean> ROOT = this.createField(DSL.name("root"), SQLDataType.BOOLEAN.nullable(false));
    public final TableField<Record, Boolean> ENABLED = this.createField(DSL.name("enabled"), SQLDataType.BOOLEAN.nullable(false));
    // admins.id, set null when that admin is deleted
    public final TableField<Record, Long> CREATED_BY = this.createField(DSL.name("created_by"), SQLDataType.BIGINT.nullable(true));
    public final TableField<Record, Instant> CREATED_AT = this.createField(DSL.name("created_at"), SQLDataType.INSTANT.nullable(false));
    public final TableField<Record, Instant> LAST_LOGIN_AT = this.createField(DSL.name("last_login_at"), SQLDataType.INSTANT.nullable(true));

    Admins() {
        super(DSL.name("noodle_admins"));
    }

}
