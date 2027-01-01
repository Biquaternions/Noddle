package io.canvasmc.noodle.service;

import io.canvasmc.noodle.database.entity.DailyStatEntity;
import io.canvasmc.noodle.database.entity.DailyStatId;
import io.canvasmc.noodle.database.entity.UserStatus;
import io.canvasmc.noodle.database.repository.ApiTokenRepository;
import io.canvasmc.noodle.database.repository.DailyStatRepository;
import io.canvasmc.noodle.database.repository.ProfileRepository;
import io.canvasmc.noodle.database.repository.UserRepository;
import io.canvasmc.noodle.types.Metric;
import io.canvasmc.noodle.types.MetricsOverview;
import io.canvasmc.noodle.types.SeriesPoint;
import jakarta.annotation.PreDestroy;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Blocking;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@NullMarked
@RequiredArgsConstructor
public class StatsService {

    private static final Logger LOGGER = LoggerFactory.getLogger(StatsService.class);
    private static final int MAX_DIMENSION_LENGTH = 64;

    private final DailyStatRepository stats;
    private final ProfileRepository profiles;
    private final UserRepository users;
    private final ApiTokenRepository tokens;
    private final TransactionTemplate transactions;
    private final Clock clock;
    private final ConcurrentMap<Key, Long> counts = new ConcurrentHashMap<>();

    public void count(final Metric metric) {
        this.count(metric, "", 1);
    }

    public void count(final Metric metric, final String dimension, final long amount) {
        try {
            final String cut = dimension.length() > MAX_DIMENSION_LENGTH
                    ? dimension.substring(0, MAX_DIMENSION_LENGTH) : dimension;
            final LocalDate day = LocalDate.ofInstant(this.clock.instant(), ZoneOffset.UTC);
            this.counts.merge(new Key(day, metric, cut), amount, Long::sum);
        } catch (final RuntimeException exception) {
            LOGGER.warn("Could not count {}", metric.code(), exception);
        }
    }

    @Blocking
    @PreDestroy
    @Scheduled(initialDelayString = "PT30S", fixedDelayString = "PT30S")
    public synchronized void flush() {
        for (final Key key : this.counts.keySet()) {
            // taken out whole: what is counted meanwhile lands under a new entry for the next flush
            final Long amount = this.counts.remove(key);
            if (amount == null) {
                continue;
            }
            try {
                this.transactions.executeWithoutResult((status) -> this.add(key, amount));
            } catch (final RuntimeException exception) {
                this.counts.merge(key, amount, Long::sum);
                LOGGER.warn("Could not write the count of {} on {}, trying again later", key.metric().code(),
                        key.day(), exception);
            }
        }
    }

    @Blocking
    public MetricsOverview overview() {
        return new MetricsOverview(
                this.profiles.count(),
                this.users.countByStatus(UserStatus.ACTIVE),
                this.users.countByStatus(UserStatus.DEACTIVATED),
                this.users.countByStatus(UserStatus.BANNED),
                this.tokens.count()
        );
    }

    @Blocking
    public List<SeriesPoint> series(final Metric metric, final LocalDate from, final LocalDate to) {
        return this.stats.findByIdMetricAndIdDayBetweenOrderByIdDayAsc(metric.code(), from, to).stream()
                .map((stat) -> new SeriesPoint(stat.getId().day(), stat.getId().dimension(), stat.getValue()))
                .toList();
    }

    private void add(final Key key, final long amount) {
        final DailyStatId id = new DailyStatId(key.day(), key.metric().code(), key.dimension());
        final DailyStatEntity stat = this.stats.findById(id).orElseGet(() -> {
            final DailyStatEntity created = new DailyStatEntity();
            created.setId(id);
            return created;
        });
        stat.setValue(stat.getValue() + amount);
        this.stats.save(stat);
    }

    private record Key(LocalDate day, Metric metric, String dimension) {
    }

}
