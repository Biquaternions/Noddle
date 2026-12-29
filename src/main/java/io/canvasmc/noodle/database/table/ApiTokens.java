package io.canvasmc.noodle.database.table;

import java.time.Instant;
import org.jooq.Record;
import org.jooq.TableField;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;
import org.jooq.impl.TableImpl;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class ApiTokens extends TableImpl<Record> {

    public static final String PRIMARY_KEY = "noodle_api_tokens_pk";
    public static final String TOKEN_HASH_UNIQUE = "noodle_api_tokens_token_hash_uq";
    // on delete cascade
    public static final String USER_FOREIGN_KEY = "noodle_api_tokens_user_fk";
    public static final String USER_INDEX = "noodle_api_tokens_user_idx";

    public final TableField<Record, Long> ID = this.createField(DSL.name("id"), SQLDataType.BIGINT.nullable(false).generatedByDefaultAsIdentity());
    public final TableField<Record, Long> USER_ID = this.createField(DSL.name("user_id"), SQLDataType.BIGINT.nullable(false));
    public final TableField<Record, String> NAME = this.createField(DSL.name("name"), SQLDataType.VARCHAR(64).nullable(false));
    // hex SHA-256 of the whole token, the token itself is never stored
    public final TableField<Record, String> TOKEN_HASH = this.createField(DSL.name("token_hash"), SQLDataType.CHAR(64).nullable(false));
    // the last 4 characters of the token, so its owner can tell their tokens apart
    public final TableField<Record, String> HINT = this.createField(DSL.name("hint"), SQLDataType.CHAR(4).nullable(false));
    public final TableField<Record, Instant> CREATED_AT = this.createField(DSL.name("created_at"), SQLDataType.INSTANT.nullable(false));
    public final TableField<Record, Instant> LAST_USED_AT = this.createField(DSL.name("last_used_at"), SQLDataType.INSTANT.nullable(true));

    ApiTokens() {
        super(DSL.name("noodle_api_tokens"));
    }

}
