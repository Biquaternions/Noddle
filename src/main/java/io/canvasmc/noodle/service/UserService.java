package io.canvasmc.noodle.service;

import io.canvasmc.noodle.database.entity.UserEntity;
import io.canvasmc.noodle.database.entity.UserStatus;
import io.canvasmc.noodle.database.repository.AdminRepository;
import io.canvasmc.noodle.database.repository.UserRepository;
import io.canvasmc.noodle.exception.ApiException;
import io.canvasmc.noodle.exception.ErrorCode;
import io.canvasmc.noodle.security.AccountSessions;
import io.canvasmc.noodle.security.authentication.AccountKind;
import io.canvasmc.noodle.security.authentication.AccountPrincipal;
import io.canvasmc.noodle.settings.NoodleSettings;
import io.canvasmc.noodle.settings.SettingsService;
import io.canvasmc.noodle.types.Metric;
import io.canvasmc.noodle.types.UserPage;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Blocking;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.KeysetScrollPosition;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.ScrollPosition;
import org.springframework.data.domain.Window;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
@NullMarked
@RequiredArgsConstructor
public class UserService {

    static final int BATCH_SIZE = 100;

    private static final Logger LOGGER = LoggerFactory.getLogger(UserService.class);

    private final UserRepository users;
    private final ProfileService profiles;
    private final AccountSessions sessions;
    private final SettingsService settings;
    private final Clock clock;
    private final AdminRepository admins;
    private final StatsService stats;

    /**
     * Finds the account of a GitHub user or creates it, and takes over the current login name and avatar. A
     * deactivated account becomes active again.
     *
     * @return the user id
     * @throws ApiException {@code ACCOUNT_DISABLED} when the account is banned
     */
    @Blocking
    public long login(final long githubId, final String login, final @Nullable String avatarUrl)
            throws ApiException {
        final Instant now = this.clock.instant();
        final Optional<UserEntity> existing = this.users.findByGithubId(githubId);
        final UserEntity user = existing.orElseGet(() -> newUser(githubId, now));
        if (user.getStatus() == UserStatus.BANNED) {
            throw new ApiException(ErrorCode.ACCOUNT_DISABLED, "This account is banned");
        }
        if (user.getStatus() == UserStatus.DEACTIVATED) {
            user.setStatus(UserStatus.ACTIVE);
            user.setStatusChangedAt(now);
        }
        user.setLogin(login);
        user.setAvatarUrl(avatarUrl);
        user.setLastLoginAt(now);
        final long id = Objects.requireNonNull(this.users.save(user).getId());
        this.stats.count(Metric.LOGINS);
        if (existing.isEmpty()) {
            this.stats.count(Metric.SIGNUPS);
        }
        return id;
    }

    @Blocking
    public UserEntity get(final long userId) throws ApiException {
        return this.users.findById(userId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "No account exists under this id"));
    }

    @Blocking
    public boolean isActive(final long userId) {
        return this.users.findById(userId).map((user) -> user.getStatus() == UserStatus.ACTIVE).orElse(false);
    }

    /**
     * Ends the user's sessions. Profiles stay until the account is deleted.
     */
    @Blocking
    public void deactivate(final long userId) throws ApiException {
        final UserEntity user = this.get(userId);
        user.setStatus(UserStatus.DEACTIVATED);
        user.setStatusChangedAt(this.clock.instant());
        user.setStatusReason(null);
        this.users.save(user);
        this.sessions.endAll(new AccountPrincipal(AccountKind.USER, userId));
    }

    /**
     * Deletes the accounts deactivated for longer than {@code account.deactivation-period}, with their profiles.
     *
     * @return how many accounts were deleted
     */
    @Blocking
    public int purgeDeactivated() {
        final Instant threshold =
                this.clock.instant().minus(this.settings.get(NoodleSettings.ACCOUNT_DEACTIVATION_PERIOD));
        int total = 0;
        while (true) {
            final List<UserEntity> batch = this.users.findByStatusAndStatusChangedAtLessThanEqual(
                    UserStatus.DEACTIVATED, threshold, Limit.of(BATCH_SIZE));
            int deleted = 0;
            for (final UserEntity user : batch) {
                if (this.purge(Objects.requireNonNull(user.getId()))) {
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

    @Blocking
    public UserPage search(final @Nullable String query, final @Nullable UserStatus status,
            final @Nullable Long before, final int limit) {
        final String name = query == null || query.isBlank() ? null : query.strip();
        final KeysetScrollPosition position =
                before == null ? ScrollPosition.keyset() : ScrollPosition.forward(Map.of("id", before));
        final Limit size = Limit.of(limit);
        final Window<UserEntity> window;
        if (name == null && status == null) {
            window = this.users.findAllByOrderByIdDesc(position, size);
        } else if (name == null) {
            window = this.users.findByStatusOrderByIdDesc(status, position, size);
        } else if (status == null) {
            window = this.users.findByLoginContainingIgnoreCaseOrderByIdDesc(name, position, size);
        } else {
            window = this.users.findByStatusAndLoginContainingIgnoreCaseOrderByIdDesc(status, name, position, size);
        }
        if (!window.hasNext()) {
            return new UserPage(window.getContent(), null);
        }
        return new UserPage(window.getContent(), window.getContent().getLast().getId());
    }

    @Blocking
    public void ban(final long userId, final @Nullable String reason, final boolean deleteProfiles,
            final long adminId) throws ApiException {
        final UserEntity user = this.get(userId);
        user.setStatus(UserStatus.BANNED);
        user.setStatusChangedAt(this.clock.instant());
        user.setStatusReason(reason);
        user.setBannedBy(this.admins.getReferenceById(adminId));
        this.users.save(user);
        this.sessions.endAll(new AccountPrincipal(AccountKind.USER, userId));
        if (deleteProfiles) {
            this.profiles.deleteAllOf(userId);
        }
    }

    @Blocking
    public void unban(final long userId) throws ApiException {
        final UserEntity user = this.get(userId);
        if (user.getStatus() != UserStatus.BANNED) {
            throw new ApiException(ErrorCode.INVALID_REQUEST, "This user is not banned");
        }
        user.setStatus(UserStatus.ACTIVE);
        user.setStatusChangedAt(this.clock.instant());
        user.setStatusReason(null);
        user.setBannedBy(null);
        this.users.save(user);
    }

    @Scheduled(initialDelayString = "PT2M", fixedDelayString = "PT1H")
    public void purgeOnSchedule() {
        try {
            final int deleted = this.purgeDeactivated();
            if (deleted > 0) {
                LOGGER.info("Deleted {} deactivated accounts", deleted);
            }
        } catch (final RuntimeException exception) {
            LOGGER.error("Deleting deactivated accounts failed", exception);
        }
    }

    private boolean purge(final long userId) {
        try {
            this.profiles.deleteAllOf(userId);
            this.sessions.endAll(new AccountPrincipal(AccountKind.USER, userId));
            this.users.deleteById(userId);
            return true;
        } catch (final RuntimeException exception) {
            LOGGER.warn("Could not delete deactivated account {}, trying again on the next run", userId, exception);
            return false;
        }
    }

    private static UserEntity newUser(final long githubId, final Instant now) {
        final UserEntity user = new UserEntity();
        user.setGithubId(githubId);
        user.setStatus(UserStatus.ACTIVE);
        user.setStatusChangedAt(now);
        user.setCreatedAt(now);
        return user;
    }

}
