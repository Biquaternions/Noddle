package io.canvasmc.noodle.database.table;

import java.time.Instant;
import org.jooq.Record;
import org.jooq.TableField;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;
import org.jooq.impl.TableImpl;
import org.jspecify.annotations.NullMarked;

/**
 * An uploaded profile. Its bytes live in the profile storage under the same id.
 */
@NullMarked
public final class Profiles extends TableImpl<Record> {

    public static final String PRIMARY_KEY = "noodle_profiles_pk";
    // no cascade on purpose: a user's profiles are deleted by the service, which also deletes their blobs
    public static final String USER_FOREIGN_KEY = "noodle_profiles_user_fk";
    // on (user_id, created_at), lists the profiles of a user
    public static final String USER_INDEX = "noodle_profiles_user_idx";
    // finds the expired profiles
    public static final String EXPIRES_AT_INDEX = "noodle_profiles_expires_at_idx";
    public static final String UPLOADER_IP_INDEX = "noodle_profiles_uploader_ip_idx";

    // from Tables.PROFILE_ID_SEQ, the public key is this id scrambled
    public final TableField<Record, Long> ID = this.createField(DSL.name("id"), SQLDataType.BIGINT.nullable(false));
    // null for anonymous uploads
    public final TableField<Record, Long> USER_ID = this.createField(DSL.name("user_id"), SQLDataType.BIGINT.nullable(true));
    // as text, IPv4 or IPv6
    public final TableField<Record, String> UPLOADER_IP = this.createField(DSL.name("uploader_ip"), SQLDataType.VARCHAR(45).nullable(false));
    public final TableField<Record, Long> SIZE_BYTES = this.createField(DSL.name("size_bytes"), SQLDataType.BIGINT.nullable(false));
    // the name of the storage that holds the blob, ProfileStorage#name
    public final TableField<Record, String> STORAGE = this.createField(DSL.name("storage"), SQLDataType.VARCHAR(8).nullable(false));

    // from the summary frame of the report, untrusted and only shown
    public final TableField<Record, String> PLATFORM_NAME = this.createField(DSL.name("platform_name"), SQLDataType.VARCHAR(64).nullable(false));
    public final TableField<Record, String> PLATFORM_VERSION = this.createField(DSL.name("platform_version"), SQLDataType.VARCHAR(64).nullable(false));
    public final TableField<Record, String> MINECRAFT_VERSION = this.createField(DSL.name("minecraft_version"), SQLDataType.VARCHAR(64).nullable(false));
    public final TableField<Record, String> PROFILER_VERSION = this.createField(DSL.name("profiler_version"), SQLDataType.VARCHAR(64).nullable(false));
    public final TableField<Record, Instant> STARTED_AT = this.createField(DSL.name("started_at"), SQLDataType.INSTANT.nullable(false));
    public final TableField<Record, Long> DURATION_MICROS = this.createField(DSL.name("duration_micros"), SQLDataType.BIGINT.nullable(false));
    public final TableField<Record, Integer> MODE = this.createField(DSL.name("mode"), SQLDataType.INTEGER.nullable(false));

    public final TableField<Record, Long> VIEWS = this.createField(DSL.name("views"), SQLDataType.BIGINT.nullable(false).defaultValue(0L));
    public final TableField<Record, Instant> CREATED_AT = this.createField(DSL.name("created_at"), SQLDataType.INSTANT.nullable(false));
    // stored and not computed, so a changed lifetime setting only affects new uploads and new extensions
    public final TableField<Record, Instant> EXPIRES_AT = this.createField(DSL.name("expires_at"), SQLDataType.INSTANT.nullable(false));
    // extending never moves expires_at past this
    public final TableField<Record, Instant> HARD_EXPIRES_AT = this.createField(DSL.name("hard_expires_at"), SQLDataType.INSTANT.nullable(false));

    Profiles() {
        super(DSL.name("noodle_profiles"));
    }

}
