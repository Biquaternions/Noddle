package io.canvasmc.noodle.database.repository;

import io.canvasmc.noodle.database.Transactions;
import io.canvasmc.noodle.database.entity.StoredSetting;
import io.canvasmc.noodle.database.table.Settings;
import io.canvasmc.noodle.database.table.Tables;
import java.time.Instant;
import java.util.Map;
import org.jooq.DSLContext;
import org.jooq.impl.DSL;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
@NullMarked
public class SettingsRepository {

    private static final Settings SETTINGS = Tables.SETTINGS;

    private final DSLContext dsl;

    public SettingsRepository(final DSLContext dsl) {
        this.dsl = dsl;
    }

    public Flux<StoredSetting> findAll() {
        return Flux.from(this.dsl.select(SETTINGS.KEY, SETTINGS.VALUE).from(SETTINGS).orderBy(SETTINGS.KEY))
                .map((record) -> new StoredSetting(record.get(SETTINGS.KEY), record.get(SETTINGS.VALUE)));
    }

    /**
     * Inserts or overwrites every given key, in one transaction: either all of them are written or none.
     *
     * @param values  key to value, in the text form of the setting's type
     * @param adminId the admin making the change, null when it isn't made by one
     */
    public Mono<Void> upsertAll(final Map<String, String> values, final Instant now, final @Nullable Long adminId) {
        if (values.isEmpty()) {
            return Mono.empty();
        }
        return Transactions.run(this.dsl, (configuration) -> {
            final DSLContext trx = configuration.dsl();
            return Flux.fromIterable(values.entrySet())
                    .concatMap((entry) -> Mono.from(trx.insertInto(SETTINGS)
                            .set(SETTINGS.KEY, entry.getKey())
                            .set(SETTINGS.VALUE, entry.getValue())
                            .set(SETTINGS.UPDATED_AT, now)
                            .set(SETTINGS.UPDATED_BY, adminId)
                            .onConflict(SETTINGS.KEY)
                            .doUpdate()
                            .set(SETTINGS.VALUE, DSL.excluded(SETTINGS.VALUE))
                            .set(SETTINGS.UPDATED_AT, DSL.excluded(SETTINGS.UPDATED_AT))
                            .set(SETTINGS.UPDATED_BY, DSL.excluded(SETTINGS.UPDATED_BY))))
                    .then();
        });
    }

}
