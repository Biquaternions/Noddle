package io.canvasmc.noodle.settings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.canvasmc.noodle.IntegrationTest;
import io.canvasmc.noodle.database.repository.SettingsRepository;
import io.canvasmc.noodle.database.table.Tables;
import io.canvasmc.noodle.exception.ApiException;
import io.canvasmc.noodle.exception.ErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import org.jooq.DSLContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import reactor.core.publisher.Mono;

@IntegrationTest
class SettingsServiceTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    @Autowired
    private SettingsService settings;

    @Autowired
    private SettingsRepository repository;

    @Autowired
    private DSLContext dsl;

    @Autowired
    private Clock clock;

    @AfterEach
    void reset() {
        Mono.from(this.dsl.deleteFrom(Tables.SETTINGS)).block(TIMEOUT);
        this.settings.reload().block(TIMEOUT);
    }

    @Test
    void aChangeIsInEffectAndSurvivesARestart() {
        this.settings.update(Map.of("lifetime.anonymous", "3d", "rate.upload.anonymous", "2/1m"), null).block(TIMEOUT);

        assertThat(this.settings.get(NoodleSettings.LIFETIME_ANONYMOUS)).isEqualTo(Duration.ofDays(3));
        assertThat(this.settings.get(NoodleSettings.RATE_UPLOAD_ANONYMOUS)).isEqualTo(new RateLimit(2, Duration.ofMinutes(1)));
        // untouched keys keep their default
        assertThat(this.settings.get(NoodleSettings.LIFETIME_REGISTERED)).isEqualTo(Duration.ofDays(30));

        // what a new instance loads is what a restart would see
        final SettingsService restarted = new SettingsService(this.repository, this.clock);
        assertThat(restarted.get(NoodleSettings.LIFETIME_ANONYMOUS)).isEqualTo(Duration.ofDays(3));
        assertThat(restarted.values()).containsEntry("lifetime.anonymous", "3d");
    }

    @Test
    void oneInvalidValueRejectsTheWholeChange() {
        final Map<String, String> changes = Map.of("lifetime.anonymous", "3d", "upload.max-size-bytes", "lots");

        assertThatThrownBy(() -> this.settings.update(changes, null).block(TIMEOUT))
                .isInstanceOfSatisfying(ApiException.class, (thrown) -> {
                    assertThat(thrown.code()).isEqualTo(ErrorCode.INVALID_SETTING);
                    assertThat(thrown.getMessage()).contains("upload.max-size-bytes");
                });

        assertThat(this.settings.get(NoodleSettings.LIFETIME_ANONYMOUS)).isEqualTo(Duration.ofDays(7));
        assertThat(this.repository.findAll().collectList().block(TIMEOUT)).isEmpty();
    }

    @Test
    void anUnknownKeyIsRejected() {
        assertThatThrownBy(() -> this.settings.update(Map.of("lifetime.forever", "1d"), null).block(TIMEOUT))
                .isInstanceOfSatisfying(ApiException.class, (thrown) -> assertThat(thrown.code()).isEqualTo(ErrorCode.UNKNOWN_SETTING));
    }

    // the check is against the values that would result, so it also catches a change to only one side
    @Test
    void theRegisteredLifetimeCantExceedTheHardOne() {
        assertThatThrownBy(() -> this.settings.update(Map.of("lifetime.registered", "120d"), null).block(TIMEOUT))
                .isInstanceOfSatisfying(ApiException.class, (thrown) -> assertThat(thrown.code()).isEqualTo(ErrorCode.INVALID_SETTING));

        // raising both at once is fine
        this.settings.update(Map.of("lifetime.registered", "120d", "lifetime.hard", "180d"), null).block(TIMEOUT);
        assertThat(this.settings.get(NoodleSettings.LIFETIME_REGISTERED)).isEqualTo(Duration.ofDays(120));

        // and so the hard one can no longer drop below it
        assertThatThrownBy(() -> this.settings.update(Map.of("lifetime.hard", "90d"), null).block(TIMEOUT))
                .isInstanceOf(ApiException.class);
    }

    // a value written by an older build must not stop the start
    @Test
    void anUnreadableStoredValueFallsBackToTheDefault() {
        this.repository.upsertAll(Map.of("lifetime.anonymous", "soon", "gone.key", "1"), this.clock.instant(), null).block(TIMEOUT);

        final SettingsService restarted = new SettingsService(this.repository, this.clock);
        assertThat(restarted.get(NoodleSettings.LIFETIME_ANONYMOUS)).isEqualTo(Duration.ofDays(7));
    }

}
