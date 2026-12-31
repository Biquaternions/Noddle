package io.canvasmc.noodle.settings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.canvasmc.noodle.IntegrationTest;
import io.canvasmc.noodle.database.entity.SettingEntity;
import io.canvasmc.noodle.database.repository.AdminRepository;
import io.canvasmc.noodle.database.repository.SettingRepository;
import io.canvasmc.noodle.exception.ApiException;
import io.canvasmc.noodle.exception.ErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@IntegrationTest
class SettingsServiceTest {

    private static final String DAYS_90 = String.valueOf(Duration.ofDays(90).toSeconds());
    private static final String DAYS_120 = String.valueOf(Duration.ofDays(120).toSeconds());
    private static final String DAYS_180 = String.valueOf(Duration.ofDays(180).toSeconds());

    @Autowired
    private SettingsService settings;
    @Autowired
    private SettingRepository repository;
    @Autowired
    private AdminRepository admins;
    @Autowired
    private Clock clock;

    @AfterEach
    void reset() {
        this.repository.deleteAll();
        this.settings.reload();
    }

    // what a new instance loads is what a restart would see
    private SettingsService restarted() {
        final SettingsService restarted = new SettingsService(this.repository, this.admins, this.clock);
        restarted.reload();
        return restarted;
    }

    private SettingEntity stored(final String key, final String value) {
        final SettingEntity entity = new SettingEntity();
        entity.setKey(key);
        entity.setValue(value);
        entity.setUpdatedAt(this.clock.instant());
        return entity;
    }

    @Test
    void aChangeIsInEffectAndSurvivesARestart() {
        this.settings.update(Map.of("lifetime.anonymous", "259200", "rate.upload.anonymous", "2/60"), null);

        assertThat(this.settings.get(NoodleSettings.LIFETIME_ANONYMOUS)).isEqualTo(Duration.ofDays(3));
        assertThat(this.settings.get(NoodleSettings.RATE_UPLOAD_ANONYMOUS)).isEqualTo(new RateLimit(2, Duration.ofMinutes(1)));
        assertThat(this.settings.get(NoodleSettings.LIFETIME_REGISTERED)).isEqualTo(Duration.ofDays(30));

        final SettingsService restarted = this.restarted();
        assertThat(restarted.get(NoodleSettings.LIFETIME_ANONYMOUS)).isEqualTo(Duration.ofDays(3));
        assertThat(restarted.values()).containsEntry("lifetime.anonymous", "259200");
    }

    @Test
    void oneInvalidValueRejectsTheWholeChange() {
        final Map<String, String> changes = Map.of("lifetime.anonymous", "259200", "upload.max-size-bytes", "lots");

        assertThatThrownBy(() -> this.settings.update(changes, null))
                .isInstanceOfSatisfying(ApiException.class, (thrown) -> {
                    assertThat(thrown.code()).isEqualTo(ErrorCode.INVALID_SETTING);
                    assertThat(thrown.getMessage()).contains("upload.max-size-bytes");
                });

        assertThat(this.settings.get(NoodleSettings.LIFETIME_ANONYMOUS)).isEqualTo(Duration.ofDays(7));
        assertThat(this.repository.count()).isZero();
    }

    @Test
    void anUnknownKeyIsRejected() {
        assertThatThrownBy(() -> this.settings.update(Map.of("lifetime.forever", "86400"), null))
                .isInstanceOfSatisfying(ApiException.class, (thrown) -> assertThat(thrown.code()).isEqualTo(ErrorCode.UNKNOWN_SETTING));
    }

    // the check is against the values that would result, so it also catches a change to only one side
    @Test
    void theRegisteredLifetimeCantExceedTheHardOne() {
        assertThatThrownBy(() -> this.settings.update(Map.of("lifetime.registered", DAYS_120), null))
                .isInstanceOfSatisfying(ApiException.class, (thrown) -> assertThat(thrown.code()).isEqualTo(ErrorCode.INVALID_SETTING));

        this.settings.update(Map.of("lifetime.registered", DAYS_120, "lifetime.hard", DAYS_180), null);
        assertThat(this.settings.get(NoodleSettings.LIFETIME_REGISTERED)).isEqualTo(Duration.ofDays(120));

        assertThatThrownBy(() -> this.settings.update(Map.of("lifetime.hard", DAYS_90), null))
                .isInstanceOf(ApiException.class);
    }

    // a value written by an older build must not stop the start
    @Test
    void anUnreadableStoredValueFallsBackToTheDefault() {
        this.repository.saveAll(List.of(this.stored("lifetime.anonymous", "soon"), this.stored("gone.key", "1")));

        assertThat(this.restarted().get(NoodleSettings.LIFETIME_ANONYMOUS)).isEqualTo(Duration.ofDays(7));
    }

}
