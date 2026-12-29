package io.canvasmc.noodle.database.table;

import java.time.Instant;
import org.jooq.Record;
import org.jooq.TableField;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;
import org.jooq.impl.TableImpl;
import org.jspecify.annotations.NullMarked;

/**
 * Accounts that logged in with GitHub.
 */
@NullMarked
public final class Users extends TableImpl<Record> {

    public static final String PRIMARY_KEY = "noodle_users_pk";
    public static final String GITHUB_ID_UNIQUE = "noodle_users_github_id_uq";
    public static final String BANNED_BY_FOREIGN_KEY = "noodle_users_banned_by_fk";
    // on (status, status_changed_at), finds the deactivated accounts that are due for deletion
    public static final String STATUS_INDEX = "noodle_users_status_idx";

    public final TableField<Record, Long> ID = this.createField(DSL.name("id"), SQLDataType.BIGINT.nullable(false).generatedByDefaultAsIdentity());
    // the numeric GitHub account id, it never changes, unlike the login
    public final TableField<Record, Long> GITHUB_ID = this.createField(DSL.name("github_id"), SQLDataType.BIGINT.nullable(false));
    public final TableField<Record, String> LOGIN = this.createField(DSL.name("login"), SQLDataType.VARCHAR(64).nullable(false));
    public final TableField<Record, String> AVATAR_URL = this.createField(DSL.name("avatar_url"), SQLDataType.VARCHAR(255).nullable(true));
    // active, deactivated or banned
    public final TableField<Record, String> STATUS = this.createField(DSL.name("status"), SQLDataType.VARCHAR(16).nullable(false));
    public final TableField<Record, Instant> STATUS_CHANGED_AT = this.createField(DSL.name("status_changed_at"), SQLDataType.INSTANT.nullable(false));
    // why the account was banned
    public final TableField<Record, String> STATUS_REASON = this.createField(DSL.name("status_reason"), SQLDataType.VARCHAR(255).nullable(true));
    // admins.id, set null when that admin is deleted
    public final TableField<Record, Long> BANNED_BY = this.createField(DSL.name("banned_by"), SQLDataType.BIGINT.nullable(true));
    public final TableField<Record, Instant> CREATED_AT = this.createField(DSL.name("created_at"), SQLDataType.INSTANT.nullable(false));
    public final TableField<Record, Instant> LAST_LOGIN_AT = this.createField(DSL.name("last_login_at"), SQLDataType.INSTANT.nullable(false));

    Users() {
        super(DSL.name("noodle_users"));
    }

}
