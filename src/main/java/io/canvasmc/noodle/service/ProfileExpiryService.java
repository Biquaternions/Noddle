package io.canvasmc.noodle.service;

import io.canvasmc.noodle.database.entity.ProfileEntity;
import io.canvasmc.noodle.database.repository.ProfileRepository;
import io.canvasmc.noodle.storage.ProfileStorage;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Blocking;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
@NullMarked
@RequiredArgsConstructor
public class ProfileExpiryService {

    static final int BATCH_SIZE = 100;

    private static final Logger LOGGER = LoggerFactory.getLogger(ProfileExpiryService.class);

    private final ProfileRepository profiles;
    private final ProfileStorage storage;
    private final Clock clock;

    /**
     * @return how many profiles were deleted
     */
    @Blocking
    public int purgeExpired() {
        // one instant for the whole run: what expires meanwhile waits for the next one
        final Instant now = this.clock.instant();
        int total = 0;
        while (true) {
            final List<ProfileEntity> batch =
                    this.profiles.findByExpiresAtLessThanEqualOrderByExpiresAt(now, Limit.of(BATCH_SIZE));
            int deleted = 0;
            for (final ProfileEntity profile : batch) {
                if (this.purge(profile)) {
                    deleted++;
                }
            }
            total += deleted;
            // what is left of a short batch failed and would only fail again
            if (deleted == 0 || batch.size() < BATCH_SIZE) {
                return total;
            }
        }
    }

    @Scheduled(initialDelayString = "PT1M", fixedDelayString = "PT5M")
    public void purgeOnSchedule() {
        try {
            final int deleted = this.purgeExpired();
            if (deleted > 0) {
                LOGGER.info("Deleted {} expired profiles", deleted);
            }
        } catch (final RuntimeException exception) {
            LOGGER.error("Deleting expired profiles failed", exception);
        }
    }

    private boolean purge(final ProfileEntity profile) {
        final long id = Objects.requireNonNull(profile.getId());
        try {
            if (profile.getStorage() == this.storage.type()) {
                this.storage.delete(id);
            } else {
                LOGGER.warn("Expired profile {} is held by the storage '{}' but '{}' is in use, deleting only its row",
                        id, profile.getStorage(), this.storage.type());
            }
            this.profiles.deleteById(id);
            return true;
        } catch (final RuntimeException exception) {
            LOGGER.warn("Could not delete expired profile {}, trying again on the next run", id, exception);
            return false;
        }
    }

}
