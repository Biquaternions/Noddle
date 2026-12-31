package io.canvasmc.noodle.ratelimit;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Expiry;
import io.canvasmc.noodle.exception.RateLimitedException;
import io.canvasmc.noodle.settings.NoodleSettings;
import io.canvasmc.noodle.settings.RateLimit;
import io.canvasmc.noodle.settings.SettingsService;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * Locks out a subject that keeps asking for profiles that don't exist
 */
@Component
@NullMarked
public class NotFoundLimiter {

    private static final long MAXIMUM_ENTRIES = 100_000L;

    private final SettingsService settings;
    private final Clock clock;
    private final Cache<String, State> states;

    public NotFoundLimiter(final SettingsService settings, final Clock clock) {
        this.settings = settings;
        this.clock = clock;
        this.states = Caffeine.newBuilder()
                .maximumSize(MAXIMUM_ENTRIES)
                .ticker(() -> nanos(this.clock.instant()))
                .expireAfter(Expiry.<String, State>writing((subject, state) -> this.remaining(
                        state.goodSince().plus(this.settings.get(NoodleSettings.RATE_FETCH_NOT_FOUND_MAX_WINDOW)))))
                .build();
    }

    public void check(final String subject) throws RateLimitedException {
        final State state = this.states.getIfPresent(subject);
        if (state == null) {
            return;
        }
        final Instant now = this.clock.instant();
        if (now.isBefore(state.blockedUntil())) {
            throw new RateLimitedException(Duration.between(now, state.blockedUntil()));
        }
    }

    /**
     * Counts a miss.
     * One more than the limit within a window locks the subject out.
     */
    public void record(final String subject) {
        final RateLimit limit = this.settings.get(NoodleSettings.RATE_FETCH_NOT_FOUND);
        final Duration maxWindow = this.settings.get(NoodleSettings.RATE_FETCH_NOT_FOUND_MAX_WINDOW);
        final Instant now = this.clock.instant();
        this.states.asMap().compute(subject, (ignored, current) -> next(current, limit, maxWindow, now));
    }

    private static State next(final @Nullable State current, final RateLimit limit, final Duration maxWindow,
            final Instant now) {
        final State base = current == null || !now.isBefore(current.goodSince().plus(maxWindow))
                ? new State(0, now, 0, now, Instant.MIN)
                : current;
        final boolean newWindow = !now.isBefore(base.windowStart().plus(limit.window()));
        final int misses = (newWindow ? 0 : base.misses()) + 1;
        final Instant windowStart = newWindow ? now : base.windowStart();
        if (misses <= limit.limit()) {
            return new State(misses, windowStart, base.level(), now, base.blockedUntil());
        }
        final Instant blockedUntil = now.plus(lockout(limit.window(), maxWindow, base.level()));
        return new State(0, now, base.level() + 1, now, blockedUntil);
    }

    private static Duration lockout(final Duration window, final Duration maxWindow, final int level) {
        // compared before multiplying so that the doubling never overflows
        if (level >= Long.SIZE - 1 || window.compareTo(maxWindow.dividedBy(1L << level)) > 0) {
            return maxWindow;
        }
        return window.multipliedBy(1L << level);
    }

    private Duration remaining(final Instant until) {
        final Duration remaining = Duration.between(this.clock.instant(), until);
        return remaining.isNegative() ? Duration.ZERO : remaining;
    }

    private static long nanos(final Instant instant) {
        return instant.getEpochSecond() * 1_000_000_000L + instant.getNano();
    }

    private record State(int misses, Instant windowStart, int level, Instant lastMiss, Instant blockedUntil) {

        Instant goodSince() {
            return this.lastMiss.isAfter(this.blockedUntil) ? this.lastMiss : this.blockedUntil;
        }

    }

}
