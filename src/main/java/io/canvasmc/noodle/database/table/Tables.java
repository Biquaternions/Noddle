package io.canvasmc.noodle.database.table;

import org.jooq.Sequence;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;
import org.jspecify.annotations.NullMarked;

/**
 * Every table of the schema. They are declared by hand, there is no code generation.
 */
@NullMarked
public final class Tables {

    public static final Settings SETTINGS = new Settings();
    public static final Admins ADMINS = new Admins();
    public static final AdminPermissions ADMIN_PERMISSIONS = new AdminPermissions();
    public static final Users USERS = new Users();
    public static final ApiTokens API_TOKENS = new ApiTokens();
    public static final Profiles PROFILES = new Profiles();
    public static final Sessions SESSIONS = new Sessions();
    public static final IpBlocks IP_BLOCKS = new IpBlocks();
    public static final StatsDaily STATS_DAILY = new StatsDaily();

    /**
     * Hands out profile ids. A sequence and not an identity column, because the id is needed before the row exists: it
     * names the stored blob, and the row is only inserted once the blob is written.
     */
    public static final Sequence<Long> PROFILE_ID_SEQ = DSL.sequence(DSL.name("noodle_profile_id_seq"), SQLDataType.BIGINT);

    private Tables() {
    }

}
