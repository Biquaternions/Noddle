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

class NotFoundLimiterTest {

    private static final Duration WINDOW = Duration.ofMinutes(1);
    private static final Duration MAX_WINDOW = Duration.ofSeconds(200);

    private final MutableClock clock = new MutableClock();
    private final SettingsService settings = mock(SettingsService.class);
    private final NotFoundLimiter limiter = new NotFoundLimiter(this.settings, this.clock);

    @BeforeEach
    void twoPerMinute() {
        when(this.settings.get(NoodleSettings.RATE_FETCH_NOT_FOUND)).thenReturn(new RateLimit(2, WINDOW));
        when(this.settings.get(NoodleSettings.RATE_FETCH_NOT_FOUND_MAX_WINDOW)).thenReturn(MAX_WINDOW);
    }

    private void miss(final int times) {
        for (int i = 0; i < times; i++) {
            this.limiter.record("a");
        }
    }

    // the time the subject is locked out for, or zero
    private Duration lockout() {
        final RateLimitedException refused =
                catchThrowableOfType(RateLimitedException.class, () -> this.limiter.check("a"));
        return refused == null ? Duration.ZERO : refused.retryAfter();
    }

    @Test
    void missesWithinTheLimitLockNobodyOut() {
        this.miss(2);
        assertThat(this.lockout()).isZero();

        // a new window, a new count
        this.clock.advance(WINDOW);
        this.miss(2);
        assertThat(this.lockout()).isZero();
    }

    @Test
    void everyLockoutIsTwiceAsLongUpToTheLongest() {
        this.miss(3);
        assertThat(this.lockout()).isEqualTo(WINDOW);
        this.clock.advance(WINDOW.minusSeconds(1));
        assertThat(this.lockout()).isEqualTo(Duration.ofSeconds(1));
        this.clock.advance(Duration.ofSeconds(1));
        assertThat(this.lockout()).isZero();

        this.miss(3);
        assertThat(this.lockout()).isEqualTo(WINDOW.multipliedBy(2));
        this.clock.advance(WINDOW.multipliedBy(2));

        this.miss(3);
        assertThat(this.lockout()).isEqualTo(MAX_WINDOW);
        this.clock.advance(MAX_WINDOW);

        this.miss(3);
        assertThat(this.lockout()).isEqualTo(MAX_WINDOW);
    }

    @Test
    void aSubjectThatBehavesForTheLongestWindowStartsOver() {
        this.miss(3);
        this.clock.advance(WINDOW);
        this.miss(3);
        assertThat(this.lockout()).isEqualTo(WINDOW.multipliedBy(2));

        this.clock.advance(WINDOW.multipliedBy(2).plus(MAX_WINDOW));
        this.miss(3);
        assertThat(this.lockout()).isEqualTo(WINDOW);
    }

    @Test
    void subjectsAreCountedApart() {
        this.miss(3);

        assertThatCode(() -> this.limiter.check("b")).doesNotThrowAnyException();
    }

}
