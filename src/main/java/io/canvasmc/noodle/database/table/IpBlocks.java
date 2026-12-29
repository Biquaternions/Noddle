package io.canvasmc.noodle.database.table;

import java.time.Instant;
import org.jooq.Record;
import org.jooq.TableField;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;
import org.jooq.impl.TableImpl;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class IpBlocks extends TableImpl<Record> {

    public static final String PRIMARY_KEY = "noodle_ip_blocks_pk";
    public static final String NETWORK_UNIQUE = "noodle_ip_blocks_network_uq";
    public static final String CREATED_BY_FOREIGN_KEY = "noodle_ip_blocks_created_by_fk";

    public final TableField<Record, Long> ID = this.createField(DSL.name("id"), SQLDataType.BIGINT.nullable(false).generatedByDefaultAsIdentity());
    // one address or a CIDR range, as text. Matched in memory, the list is small and cached
    public final TableField<Record, String> NETWORK = this.createField(DSL.name("network"), SQLDataType.VARCHAR(49).nullable(false));
    public final TableField<Record, String> REASON = this.createField(DSL.name("reason"), SQLDataType.VARCHAR(255).nullable(true));
    // admins.id, set null when that admin is deleted
    public final TableField<Record, Long> CREATED_BY = this.createField(DSL.name("created_by"), SQLDataType.BIGINT.nullable(true));
    public final TableField<Record, Instant> CREATED_AT = this.createField(DSL.name("created_at"), SQLDataType.INSTANT.nullable(false));
    // null never expires
    public final TableField<Record, Instant> EXPIRES_AT = this.createField(DSL.name("expires_at"), SQLDataType.INSTANT.nullable(true));

    IpBlocks() {
        super(DSL.name("noodle_ip_blocks"));
    }

}
