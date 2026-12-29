package io.canvasmc.noodle.settings;

import java.time.Duration;
import java.util.List;
import org.jspecify.annotations.NullMarked;

/**
 * Every setting that is stored in the database and edited from the admin panel. Connection details and secrets are
 * not here, they come from the environment.
 */
@NullMarked
public final class NoodleSettings {

    public static final Setting<Boolean> UPLOAD_ENABLED = new Setting<>(
            "upload.enabled", SettingType.BOOLEAN, true,
            "Whether profiles can be uploaded at all."
    );
    public static final Setting<Boolean> UPLOAD_ANONYMOUS_ENABLED = new Setting<>(
            "upload.anonymous-enabled", SettingType.BOOLEAN, true,
            "Whether profiles can be uploaded without an API token."
    );
    public static final Setting<Long> UPLOAD_MAX_SIZE_BYTES = new Setting<>(
            "upload.max-size-bytes", SettingType.POSITIVE_LONG, 10L * 1024L * 1024L,
            "The largest profile that is accepted, in bytes."
    );

    public static final Setting<Duration> LIFETIME_ANONYMOUS = new Setting<>(
            "lifetime.anonymous", SettingType.DURATION, Duration.ofDays(7),
            "How long an anonymous profile is kept."
    );
    public static final Setting<Duration> LIFETIME_REGISTERED = new Setting<>(
            "lifetime.registered", SettingType.DURATION, Duration.ofDays(30),
            "How long a profile of an account is kept after its upload or its last extension."
    );
    public static final Setting<Duration> LIFETIME_HARD = new Setting<>(
            "lifetime.hard", SettingType.DURATION, Duration.ofDays(90),
            "The longest a profile of an account is kept after its upload, however often it is extended."
    );

    public static final Setting<RateLimit> RATE_UPLOAD_ANONYMOUS = new Setting<>(
            "rate.upload.anonymous", SettingType.RATE_LIMIT, new RateLimit(5, Duration.ofMinutes(10)),
            "Anonymous uploads per address."
    );
    public static final Setting<RateLimit> RATE_UPLOAD_REGISTERED = new Setting<>(
            "rate.upload.registered", SettingType.RATE_LIMIT, new RateLimit(30, Duration.ofMinutes(10)),
            "Uploads per account."
    );
    public static final Setting<RateLimit> RATE_FETCH = new Setting<>(
            "rate.fetch", SettingType.RATE_LIMIT, new RateLimit(60, Duration.ofMinutes(2)),
            "Profile downloads per address."
    );
    public static final Setting<RateLimit> RATE_FETCH_NOT_FOUND = new Setting<>(
            "rate.fetch-not-found", SettingType.RATE_LIMIT, new RateLimit(10, Duration.ofMinutes(10)),
            "Downloads of profiles that don't exist per address. The window doubles each time it is exceeded."
    );
    public static final Setting<Duration> RATE_FETCH_NOT_FOUND_MAX_WINDOW = new Setting<>(
            "rate.fetch-not-found.max-window", SettingType.DURATION, Duration.ofHours(24),
            "The longest the window of downloads of missing profiles grows to."
    );
    public static final Setting<RateLimit> RATE_LOGIN_TARGET = new Setting<>(
            "rate.login.target", SettingType.RATE_LIMIT, new RateLimit(10, Duration.ofMinutes(5)),
            "Failed logins per account or token."
    );
    public static final Setting<RateLimit> RATE_LOGIN_ADDRESS = new Setting<>(
            "rate.login.address", SettingType.RATE_LIMIT, new RateLimit(30, Duration.ofMinutes(5)),
            "Failed logins per address."
    );

    public static final Setting<Integer> TOKENS_MAX_PER_USER = new Setting<>(
            "tokens.max-per-user", SettingType.POSITIVE_INT, 10,
            "How many API tokens an account can have."
    );
    public static final Setting<Duration> ACCOUNT_DEACTIVATION_PERIOD = new Setting<>(
            "account.deactivation-period", SettingType.DURATION, Duration.ofDays(30),
            "How long a deactivated account is kept before it is deleted."
    );
    public static final Setting<Duration> SESSION_IDLE = new Setting<>(
            "session.idle", SettingType.DURATION, Duration.ofHours(12),
            "How long a panel session lasts without being used."
    );
    public static final Setting<Duration> SESSION_ABSOLUTE = new Setting<>(
            "session.absolute", SettingType.DURATION, Duration.ofDays(7),
            "How long a panel session lasts at most."
    );

    /**
     * In the order the admin panel shows them.
     */
    public static final List<Setting<?>> ALL = List.of(
            UPLOAD_ENABLED,
            UPLOAD_ANONYMOUS_ENABLED,
            UPLOAD_MAX_SIZE_BYTES,
            LIFETIME_ANONYMOUS,
            LIFETIME_REGISTERED,
            LIFETIME_HARD,
            RATE_UPLOAD_ANONYMOUS,
            RATE_UPLOAD_REGISTERED,
            RATE_FETCH,
            RATE_FETCH_NOT_FOUND,
            RATE_FETCH_NOT_FOUND_MAX_WINDOW,
            RATE_LOGIN_TARGET,
            RATE_LOGIN_ADDRESS,
            TOKENS_MAX_PER_USER,
            ACCOUNT_DEACTIVATION_PERIOD,
            SESSION_IDLE,
            SESSION_ABSOLUTE
    );

    private NoodleSettings() {
    }

}
