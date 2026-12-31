package io.canvasmc.noodle.settings;

import io.canvasmc.noodle.database.entity.SettingEntity;
import io.canvasmc.noodle.database.repository.AdminRepository;
import io.canvasmc.noodle.database.repository.SettingRepository;
import io.canvasmc.noodle.exception.ApiException;
import io.canvasmc.noodle.exception.ErrorCode;
import jakarta.annotation.PostConstruct;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Blocking;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * The current value of every setting, held in memory and reloaded after every change.
 */
@Service
@NullMarked
@RequiredArgsConstructor
public class SettingsService {

    private static final Logger LOGGER = LoggerFactory.getLogger(SettingsService.class);
    private static final Map<String, Setting<?>> SETTINGS_BY_KEY = NoodleSettings.ALL.stream()
            .collect(Collectors.toUnmodifiableMap(Setting::key, Function.identity()));

    private final SettingRepository repository;
    private final AdminRepository admins;
    private final Clock clock;

    private volatile Map<String, Object> values = Map.of();

    public <T> T get(final Setting<T> setting) {
        return valueOf(this.values, setting);
    }

    /**
     * @return every setting with its current value as text, in the order of {@link NoodleSettings#ALL}
     */
    public Map<String, String> values() {
        final Map<String, Object> current = this.values;
        final Map<String, String> texts = new LinkedHashMap<>();
        for (final Setting<?> setting : NoodleSettings.ALL) {
            texts.put(setting.key(), format(setting, valueOf(current, setting)));
        }
        return Collections.unmodifiableMap(texts);
    }

    @Blocking
    @PostConstruct
    public void reload() {
        final Map<String, Object> loaded = new HashMap<>();
        for (final SettingEntity entity : this.repository.findAll()) {
            final Setting<?> setting = SETTINGS_BY_KEY.get(entity.getKey());
            if (setting == null) {
                continue;
            }
            try {
                loaded.put(setting.key(), setting.type().parse(entity.getValue()));
            } catch (final IllegalArgumentException e) {
                LOGGER.warn("Ignoring the unreadable stored value of setting {}, using its default: {}",
                        setting.key(), e.getMessage());
            }
        }
        this.values = Map.copyOf(loaded);
    }

    /**
     * @param adminId null when the change isn't made by an admin
     */
    @Blocking
    public void update(final Map<String, String> changes, final @Nullable Long adminId) throws ApiException {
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

        final Instant now = this.clock.instant();
        final List<SettingEntity> entities = new ArrayList<>(normalized.size());
        for (final Map.Entry<String, String> entry : normalized.entrySet()) {
            final SettingEntity entity = new SettingEntity();
            entity.setKey(entry.getKey());
            entity.setValue(entry.getValue());
            entity.setUpdatedAt(now);
            entity.setUpdatedBy(adminId == null ? null : this.admins.getReferenceById(adminId));
            entities.add(entity);
        }
        // saveAll runs in one transaction, so either every row is written or none is
        this.repository.saveAll(entities);
        this.reload();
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

    // the map only holds values parsed with the type of the setting of their key
    @SuppressWarnings("unchecked")
    private static <T> T valueOf(final Map<String, Object> values, final Setting<T> setting) {
        final Object value = values.get(setting.key());
        return value == null ? setting.defaultValue() : (T) value;
    }

    @SuppressWarnings("unchecked")
    private static <T> String format(final Setting<T> setting, final Object value) {
        return setting.type().format((T) value);
    }

}
