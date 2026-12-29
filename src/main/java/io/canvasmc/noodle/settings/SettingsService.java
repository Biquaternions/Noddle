package io.canvasmc.noodle.settings;

import io.canvasmc.noodle.database.entity.StoredSetting;
import io.canvasmc.noodle.database.repository.SettingsRepository;
import io.canvasmc.noodle.exception.ApiException;
import io.canvasmc.noodle.exception.ErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * The current value of every setting, read from memory.
 *
 * <p>The values are loaded from the database when the service is created and again after every change, so
 * {@link #get} never touches the database. A key without a row has its default. A row whose value can no longer be
 * read (its type changed) is logged and treated as missing, and a row of a key that no longer exists is ignored.</p>
 */
@Service
@NullMarked
public class SettingsService {

    private static final Logger LOGGER = LoggerFactory.getLogger(SettingsService.class);
    private static final Duration LOAD_TIMEOUT = Duration.ofSeconds(30);
    private static final Map<String, Setting<?>> SETTINGS_BY_KEY = NoodleSettings.ALL.stream()
            .collect(Collectors.toUnmodifiableMap(Setting::key, Function.identity()));

    private final SettingsRepository repository;
    private final Clock clock;
    // key to value for every setting of NoodleSettings.ALL, never modified, replaced as a whole
    private volatile Map<String, Object> values;

    /**
     * Loads the values, blocking until they are there: nothing may read a setting before that.
     */
    public SettingsService(final SettingsRepository repository, final Clock clock) {
        this.repository = repository;
        this.clock = clock;
        this.values = Objects.requireNonNull(this.load().block(LOAD_TIMEOUT), "settings were not loaded");
    }

    public <T> T get(final Setting<T> setting) {
        return valueOf(this.values, setting);
    }

    /**
     * @return every key of {@link NoodleSettings#ALL} with its current value as text, in that order
     */
    public Map<String, String> values() {
        final Map<String, Object> current = this.values;
        final Map<String, String> texts = new LinkedHashMap<>();
        for (final Setting<?> setting : NoodleSettings.ALL) {
            texts.put(setting.key(), format(setting, current.get(setting.key())));
        }
        return Collections.unmodifiableMap(texts);
    }

    /**
     * Reads the values from the database again.
     */
    public Mono<Void> reload() {
        return this.load().doOnNext((loaded) -> this.values = loaded).then();
    }

    /**
     * Changes settings. Either every change is applied or none is: nothing is written unless every key exists, every
     * value parses, and the values that would result are consistent with each other. The new values are in effect once
     * this completes.
     *
     * <p>Consistent means {@code lifetime.registered} is not longer than {@code lifetime.hard}, and
     * {@code session.idle} is not longer than {@code session.absolute}.</p>
     *
     * @param changes key to new value as text
     * @param adminId the admin making the change, null when it isn't made by one
     * @return fails with an {@link io.canvasmc.noodle.exception.ApiException}: {@code UNKNOWN_SETTING} for a key that
     *     doesn't exist, {@code INVALID_SETTING} for a value that doesn't parse or an inconsistent result. The message
     *     names the key
     */
    public Mono<Void> update(final Map<String, String> changes, final @Nullable Long adminId) {
        return Mono.fromCallable(() -> this.validate(changes))
                .flatMap((normalized) -> this.repository.upsertAll(normalized, this.clock.instant(), adminId))
                .then(Mono.defer(this::reload));
    }

    /**
     * @return the changes with every value in the canonical text form of its type
     * @throws ApiException when a key doesn't exist, a value doesn't parse or the result is inconsistent
     */
    private Map<String, String> validate(final Map<String, String> changes) {
        final Map<String, Object> resulting = new HashMap<>(this.values);
        final Map<String, String> normalized = new LinkedHashMap<>();
        for (final Map.Entry<String, String> change : changes.entrySet()) {
            final String key = change.getKey();
            final Setting<?> setting = SETTINGS_BY_KEY.get(key);
            if (setting == null) {
                throw new ApiException(ErrorCode.UNKNOWN_SETTING, "Unknown setting: " + key);
            }
            final Object parsed;
            try {
                parsed = setting.type().parse(change.getValue());
            } catch (final IllegalArgumentException e) {
                throw new ApiException(ErrorCode.INVALID_SETTING, "Invalid value for " + key + ": " + e.getMessage());
            }
            resulting.put(key, parsed);
            normalized.put(key, format(setting, parsed));
        }
        requireNotLonger(resulting, NoodleSettings.LIFETIME_REGISTERED, NoodleSettings.LIFETIME_HARD);
        requireNotLonger(resulting, NoodleSettings.SESSION_IDLE, NoodleSettings.SESSION_ABSOLUTE);
        return normalized;
    }

    private static void requireNotLonger(
            final Map<String, Object> values,
            final Setting<Duration> shorter,
            final Setting<Duration> longer
    ) {
        final Duration shorterValue = valueOf(values, shorter);
        final Duration longerValue = valueOf(values, longer);
        if (shorterValue.compareTo(longerValue) > 0) {
            throw new ApiException(ErrorCode.INVALID_SETTING, String.format(
                    "%s (%s) must not be longer than %s (%s)",
                    shorter.key(), shorter.type().format(shorterValue),
                    longer.key(), longer.type().format(longerValue)
            ));
        }
    }

    private Mono<Map<String, Object>> load() {
        return this.repository.findAll()
                .collectMap(StoredSetting::key, StoredSetting::value)
                .map(SettingsService::snapshot);
    }

    private static Map<String, Object> snapshot(final Map<String, String> stored) {
        final Map<String, Object> snapshot = new HashMap<>();
        for (final Setting<?> setting : NoodleSettings.ALL) {
            final String text = stored.get(setting.key());
            Object value = setting.defaultValue();
            if (text != null) {
                try {
                    value = setting.type().parse(text);
                } catch (final IllegalArgumentException e) {
                    LOGGER.warn("Ignoring the unreadable stored value of setting {}, using its default: {}",
                            setting.key(), e.getMessage());
                }
            }
            snapshot.put(setting.key(), value);
        }
        return Map.copyOf(snapshot);
    }

    @SuppressWarnings("unchecked")
    private static <T> T valueOf(final Map<String, Object> values, final Setting<T> setting) {
        final Object value = values.get(setting.key());
        return value == null ? setting.defaultValue() : (T) value;
    }

    @SuppressWarnings("unchecked")
    private static <T> String format(final Setting<T> setting, final @Nullable Object value) {
        return setting.type().format(value == null ? setting.defaultValue() : (T) value);
    }

}
