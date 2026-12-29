package io.canvasmc.noodle.database.schema;

import io.canvasmc.noodle.database.Transactions;
import io.canvasmc.noodle.database.table.AdminPermissions;
import io.canvasmc.noodle.database.table.Admins;
import io.canvasmc.noodle.database.table.ApiTokens;
import io.canvasmc.noodle.database.table.IpBlocks;
import io.canvasmc.noodle.database.table.Profiles;
import io.canvasmc.noodle.database.table.Sessions;
import io.canvasmc.noodle.database.table.Settings;
import io.canvasmc.noodle.database.table.StatsDaily;
import io.canvasmc.noodle.database.table.Tables;
import io.canvasmc.noodle.database.table.Users;
import java.util.List;
import org.jooq.DSLContext;
import org.jooq.Query;
import org.jooq.RowCountQuery;
import org.jooq.impl.DSL;
import org.jspecify.annotations.NullMarked;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Creates whatever is missing of the schema: the tables of {@link io.canvasmc.noodle.database.table.Tables}, their
 * constraints, their indexes and the profile id sequence.
 *
 * <p>Safe to run on every start and from several instances at once: everything runs in one transaction guarded by a
 * PostgreSQL advisory lock, and every statement is {@code IF NOT EXISTS}.</p>
 *
 * <p>There is no schema version and no migration. A change to a table that already exists is not applied, the schema
 * has to be dropped and created again.</p>
 */
@NullMarked
public class SchemaInitializer {

    // arbitrary, tells this lock apart from other advisory locks
    private static final long ADVISORY_LOCK_KEY = 0x4e4f4f444c45L; // "NOODLE"

    private final DSLContext dsl;

    public SchemaInitializer(final DSLContext dsl) {
        this.dsl = dsl;
    }

    /**
     * @return completes once the schema is complete
     */
    public Mono<Void> initialize() {
        return Transactions.run(this.dsl, (configuration) -> {
            final DSLContext trx = configuration.dsl();
            return Mono.from(trx.query("select pg_advisory_xact_lock({0})", DSL.val(ADVISORY_LOCK_KEY)))
                    .thenMany(Flux.fromIterable(statements(trx)).concatMap(SchemaInitializer::execute))
                    .then();
        });
    }

    // Query has no reactive execution of its own, only RowCountQuery does, and every DDL statement is one
    private static Mono<Integer> execute(final Query query) {
        if (query instanceof final RowCountQuery rowCountQuery) {
            return Mono.from(rowCountQuery);
        }
        return Mono.error(new IllegalStateException("Not a row count query: " + query));
    }

    /**
     * Every statement of the schema, in an order that satisfies the foreign keys: the sequence, then each table with
     * its constraints (named by the constants of its table class, behaving as the comments there say), then the
     * indexes.
     */
    private static List<Query> statements(final DSLContext dsl) {
        final Admins admins = Tables.ADMINS;
        final AdminPermissions adminPermissions = Tables.ADMIN_PERMISSIONS;
        final Settings settings = Tables.SETTINGS;
        final Users users = Tables.USERS;
        final ApiTokens apiTokens = Tables.API_TOKENS;
        final Profiles profiles = Tables.PROFILES;
        final Sessions sessions = Tables.SESSIONS;
        final IpBlocks ipBlocks = Tables.IP_BLOCKS;
        final StatsDaily statsDaily = Tables.STATS_DAILY;
        return List.of(
                dsl.createSequenceIfNotExists(Tables.PROFILE_ID_SEQ),

                dsl.createTableIfNotExists(admins)
                        .columns(admins.fields())
                        .constraints(
                                DSL.constraint(Admins.PRIMARY_KEY).primaryKey(admins.ID),
                                DSL.constraint(Admins.USERNAME_UNIQUE).unique(admins.USERNAME),
                                DSL.constraint(Admins.CREATED_BY_FOREIGN_KEY).foreignKey(admins.CREATED_BY)
                                        .references(admins, admins.ID).onDeleteSetNull()
                        ),
                dsl.createTableIfNotExists(adminPermissions)
                        .columns(adminPermissions.fields())
                        .constraints(
                                DSL.constraint(AdminPermissions.PRIMARY_KEY)
                                        .primaryKey(adminPermissions.ADMIN_ID, adminPermissions.PERMISSION),
                                DSL.constraint(AdminPermissions.ADMIN_FOREIGN_KEY).foreignKey(adminPermissions.ADMIN_ID)
                                        .references(admins, admins.ID).onDeleteCascade()
                        ),
                dsl.createTableIfNotExists(settings)
                        .columns(settings.fields())
                        .constraints(
                                DSL.constraint(Settings.PRIMARY_KEY).primaryKey(settings.KEY),
                                DSL.constraint(Settings.UPDATED_BY_FOREIGN_KEY).foreignKey(settings.UPDATED_BY)
                                        .references(admins, admins.ID).onDeleteSetNull()
                        ),
                dsl.createTableIfNotExists(users)
                        .columns(users.fields())
                        .constraints(
                                DSL.constraint(Users.PRIMARY_KEY).primaryKey(users.ID),
                                DSL.constraint(Users.GITHUB_ID_UNIQUE).unique(users.GITHUB_ID),
                                DSL.constraint(Users.BANNED_BY_FOREIGN_KEY).foreignKey(users.BANNED_BY)
                                        .references(admins, admins.ID).onDeleteSetNull()
                        ),
                dsl.createTableIfNotExists(apiTokens)
                        .columns(apiTokens.fields())
                        .constraints(
                                DSL.constraint(ApiTokens.PRIMARY_KEY).primaryKey(apiTokens.ID),
                                DSL.constraint(ApiTokens.TOKEN_HASH_UNIQUE).unique(apiTokens.TOKEN_HASH),
                                DSL.constraint(ApiTokens.USER_FOREIGN_KEY).foreignKey(apiTokens.USER_ID)
                                        .references(users, users.ID).onDeleteCascade()
                        ),
                dsl.createTableIfNotExists(profiles)
                        .columns(profiles.fields())
                        .constraints(
                                DSL.constraint(Profiles.PRIMARY_KEY).primaryKey(profiles.ID),
                                DSL.constraint(Profiles.USER_FOREIGN_KEY).foreignKey(profiles.USER_ID)
                                        .references(users, users.ID)
                        ),
                dsl.createTableIfNotExists(sessions)
                        .columns(sessions.fields())
                        .constraints(
                                DSL.constraint(Sessions.PRIMARY_KEY).primaryKey(sessions.ID),
                                DSL.constraint(Sessions.TOKEN_HASH_UNIQUE).unique(sessions.TOKEN_HASH),
                                DSL.constraint(Sessions.USER_FOREIGN_KEY).foreignKey(sessions.USER_ID)
                                        .references(users, users.ID).onDeleteCascade(),
                                DSL.constraint(Sessions.ADMIN_FOREIGN_KEY).foreignKey(sessions.ADMIN_ID)
                                        .references(admins, admins.ID).onDeleteCascade(),
                                DSL.constraint(Sessions.PRINCIPAL_CHECK).check(
                                        sessions.USER_ID.isNotNull().and(sessions.ADMIN_ID.isNull())
                                                .or(sessions.USER_ID.isNull().and(sessions.ADMIN_ID.isNotNull()))
                                )
                        ),
                dsl.createTableIfNotExists(ipBlocks)
                        .columns(ipBlocks.fields())
                        .constraints(
                                DSL.constraint(IpBlocks.PRIMARY_KEY).primaryKey(ipBlocks.ID),
                                DSL.constraint(IpBlocks.NETWORK_UNIQUE).unique(ipBlocks.NETWORK),
                                DSL.constraint(IpBlocks.CREATED_BY_FOREIGN_KEY).foreignKey(ipBlocks.CREATED_BY)
                                        .references(admins, admins.ID).onDeleteSetNull()
                        ),
                dsl.createTableIfNotExists(statsDaily)
                        .columns(statsDaily.fields())
                        .constraints(
                                DSL.constraint(StatsDaily.PRIMARY_KEY)
                                        .primaryKey(statsDaily.DAY, statsDaily.METRIC, statsDaily.DIMENSION)
                        ),

                dsl.createIndexIfNotExists(Users.STATUS_INDEX)
                        .on(users, users.STATUS, users.STATUS_CHANGED_AT),
                dsl.createIndexIfNotExists(ApiTokens.USER_INDEX)
                        .on(apiTokens, apiTokens.USER_ID),
                dsl.createIndexIfNotExists(Profiles.USER_INDEX)
                        .on(profiles, profiles.USER_ID, profiles.CREATED_AT),
                dsl.createIndexIfNotExists(Profiles.EXPIRES_AT_INDEX)
                        .on(profiles, profiles.EXPIRES_AT),
                dsl.createIndexIfNotExists(Profiles.UPLOADER_IP_INDEX)
                        .on(profiles, profiles.UPLOADER_IP),
                dsl.createIndexIfNotExists(Sessions.USER_INDEX)
                        .on(sessions, sessions.USER_ID),
                dsl.createIndexIfNotExists(Sessions.ADMIN_INDEX)
                        .on(sessions, sessions.ADMIN_ID),
                dsl.createIndexIfNotExists(Sessions.EXPIRES_AT_INDEX)
                        .on(sessions, sessions.EXPIRES_AT)
        );
    }

}
