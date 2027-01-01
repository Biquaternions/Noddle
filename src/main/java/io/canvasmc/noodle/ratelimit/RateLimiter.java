package io.canvasmc.noodle.ratelimit;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Expiry;
import io.canvasmc.noodle.exception.RateLimitedException;
import io.canvasmc.noodle.settings.RateLimit;
import io.canvasmc.noodle.settings.Setting;
import io.canvasmc.noodle.settings.SettingsService;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import io.github.bucket4j.EstimationProbe;
import io.github.bucket4j.TimeMeter;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.jspecify.annotations.NullMarked;
import org.springframework.stereotype.Component;

/**
 * Counts uses per subject in memory
 */
@Component
@NullMarked
public class RateLimiter {

    private static final long MAXIMUM_ENTRIES = 100_000L;

    private final SettingsService settings;
    private final Clock clock;
    private final TimeMeter timeMeter;
    private final Cache<Key, Entry> buckets;

    public RateLimiter(final SettingsService settings, final Clock clock) {
        this.settings = settings;
        this.clock = clock;
        this.timeMeter = new ClockTimeMeter(clock);
        this.buckets = Caffeine.newBuilder()
                .maximumSize(MAXIMUM_ENTRIES)
                .ticker(() -> nanos(this.clock.instant()))
                .expireAfter(Expiry.<Key, Entry>accessing((key, entry) -> entry.limit().window()))
                .build();
    }

    /**
     * Counts one use
     *
     * @param subject who is counted, like an address or {@code user:42}
     */
    public void check(final Setting<RateLimit> setting, final String subject) throws RateLimitedException {
        final ConsumptionProbe probe = this.bucket(setting, subject).tryConsumeAndReturnRemaining(1L);
        if (!probe.isConsumed()) {
            throw new RateLimitedException(Duration.ofNanos(probe.getNanosToWaitForRefill()));
        }
    }

    /**
     * Like {@link #check} without counting a use
     */
    public void checkAvailable(final Setting<RateLimit> setting, final String subject) throws RateLimitedException {
        final EstimationProbe probe = this.bucket(setting, subject).estimateAbilityToConsume(1L);
        if (!probe.canBeConsumed()) {
            throw new RateLimitedException(Duration.ofNanos(probe.getNanosToWaitForRefill()));
        }
    }

    public void record(final Setting<RateLimit> setting, final String subject) {
        this.bucket(setting, subject).tryConsume(1L);
    }

    private Bucket bucket(final Setting<RateLimit> setting, final String subject) {
        final RateLimit limit = this.settings.get(setting);
        final Key key = new Key(setting.key(), subject);
        final Entry entry = this.buckets.asMap().compute(key, (ignored, current) ->
                current != null && current.limit().equals(limit) ? current : this.newEntry(limit));
        return entry.bucket();
    }

    private Entry newEntry(final RateLimit limit) {
        final Bucket bucket = Bucket.builder()
                .addLimit(bandwidth -> bandwidth.capacity(limit.limit()).refillGreedy(limit.limit(), limit.window()))
                .withCustomTimePrecision(this.timeMeter)
                .build();
        return new Entry(limit, bucket);
    }

    private static long nanos(final Instant instant) {
        return instant.getEpochSecond() * 1_000_000_000L + instant.getNano();
    }

    private record Key(String setting, String subject) {
    }

    private record Entry(RateLimit limit, Bucket bucket) {
    }

    private record ClockTimeMeter(Clock clock) implements TimeMeter {

        @Override
        public long currentTimeNanos() {
            return nanos(this.clock.instant());
        }

        @Override
        public boolean isWallClockBased() {
            return true;
        }

    }

}
