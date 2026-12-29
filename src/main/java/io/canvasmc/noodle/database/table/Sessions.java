package io.canvasmc.noodle.database.table;

import java.time.Instant;
import org.jooq.Record;
import org.jooq.TableField;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;
import org.jooq.impl.TableImpl;
import org.jspecify.annotations.NullMarked;

/**
 * Panel sessions, of a user or of an admin.
 */
@NullMarked
public final class Sessions extends TableImpl<Record> {

    public static final String PRIMARY_KEY = "noodle_sessions_pk";
    public static final String TOKEN_HASH_UNIQUE = "noodle_sessions_token_hash_uq";
    // on delete cascade
    public static final String USER_FOREIGN_KEY = "noodle_sessions_user_fk";
    // on delete cascade
    public static final String ADMIN_FOREIGN_KEY = "noodle_sessions_admin_fk";
    // exactly one of user_id and admin_id is set
    public static final String PRINCIPAL_CHECK = "noodle_sessions_principal_ck";
    public static final String USER_INDEX = "noodle_sessions_user_idx";
    public static final String ADMIN_INDEX = "noodle_sessions_admin_idx";
    public static final String EXPIRES_AT_INDEX = "noodle_sessions_expires_at_idx";

    public final TableField<Record, Long> ID = this.createField(DSL.name("id"), SQLDataType.BIGINT.nullable(false).generatedByDefaultAsIdentity());
    // hex SHA-256 of the cookie value
    public final TableField<Record, String> TOKEN_HASH = this.createField(DSL.name("token_hash"), SQLDataType.CHAR(64).nullable(false));
    public final TableField<Record, Long> USER_ID = this.createField(DSL.name("user_id"), SQLDataType.BIGINT.nullable(true));
    public final TableField<Record, Long> ADMIN_ID = this.createField(DSL.name("admin_id"), SQLDataType.BIGINT.nullable(true));
    public final TableField<Record, Instant> CREATED_AT = this.createField(DSL.name("created_at"), SQLDataType.INSTANT.nullable(false));
    public final TableField<Record, Instant> LAST_SEEN_AT = this.createField(DSL.name("last_seen_at"), SQLDataType.INSTANT.nullable(false));
    // absolute expiry
    public final TableField<Record, Instant> EXPIRES_AT = this.createField(DSL.name("expires_at"), SQLDataType.INSTANT.nullable(false));

    Sessions() {
        super(DSL.name("noodle_sessions"));
    }

}
