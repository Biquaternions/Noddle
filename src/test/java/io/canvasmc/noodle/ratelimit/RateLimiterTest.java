package io.canvasmc.noodle.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.canvasmc.noodle.MutableClock;
import io.canvasmc.noodle.exception.RateLimitedException;
import io.canvasmc.noodle.settings.NoodleSettings;
import io.canvasmc.noodle.settings.RateLimit;
import io.canvasmc.noodle.settings.SettingsService;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RateLimiterTest {

    private final MutableClock clock = new MutableClock();
    private final SettingsService settings = mock(SettingsService.class);
    private final RateLimiter limiter = new RateLimiter(this.settings, this.clock);

    @BeforeEach
    void threePerMinute() {
        when(this.settings.get(NoodleSettings.RATE_FETCH)).thenReturn(new RateLimit(3, Duration.ofMinutes(1)));
        when(this.settings.get(NoodleSettings.RATE_UPLOAD_ANONYMOUS))
                .thenReturn(new RateLimit(3, Duration.ofMinutes(1)));
    }

    private void use(final int times, final String subject) {
        for (int i = 0; i < times; i++) {
            this.limiter.check(NoodleSettings.RATE_FETCH, subject);
        }
    }

    private RateLimitedException refusal(final String subject) {
        return catchThrowableOfType(RateLimitedException.class,
                () -> this.limiter.check(NoodleSettings.RATE_FETCH, subject));
    }

    @Test
    void theUseAfterTheLastAllowedOneIsRefusedUntilTimeHasPassed() {
        this.use(3, "a");

        final RateLimitedException refused = this.refusal("a");
        assertThat(refused).isNotNull();
        assertThat(refused.retryAfter()).isPositive().isLessThanOrEqualTo(Duration.ofMinutes(1));

        // waiting as long as told is enough for one more, and only one
        this.clock.advance(refused.retryAfter());
        this.use(1, "a");
        assertThat(this.refusal("a")).isNotNull();

        this.clock.advance(Duration.ofMinutes(1));
        this.use(3, "a");
    }

    @Test
    void subjectsAndLimitsAreCountedApart() {
        this.use(3, "a");

        assertThatCode(() -> this.use(3, "b")).doesNotThrowAnyException();
        assertThatCode(() -> this.limiter.check(NoodleSettings.RATE_UPLOAD_ANONYMOUS, "a")).doesNotThrowAnyException();
        assertThat(this.refusal("a")).isNotNull();
    }

    @Test
    void aChangedSettingApplies() {
        this.use(3, "a");
        when(this.settings.get(NoodleSettings.RATE_FETCH)).thenReturn(new RateLimit(1, Duration.ofMinutes(1)));

        this.use(1, "a");
        assertThat(this.refusal("a")).isNotNull();
    }

    // how failed logins are counted: asking alone uses nothing up
    @Test
    void onlyRecordedUsesCountWhenAskingFirst() {
        for (int i = 0; i < 10; i++) {
            this.limiter.checkAvailable(NoodleSettings.RATE_FETCH, "a");
        }
        for (int i = 0; i < 3; i++) {
            this.limiter.record(NoodleSettings.RATE_FETCH, "a");
        }

        final RateLimitedException refused = catchThrowableOfType(RateLimitedException.class,
                () -> this.limiter.checkAvailable(NoodleSettings.RATE_FETCH, "a"));
        assertThat(refused).isNotNull();
        assertThat(refused.retryAfter()).isPositive();
        // one more than there is doesn't break anything
        assertThatCode(() -> this.limiter.record(NoodleSettings.RATE_FETCH, "a")).doesNotThrowAnyException();
    }

}
