package io.canvasmc.noodle.service;

import io.canvasmc.amethyst.proto.Header;
import io.canvasmc.noodle.database.entity.ProfileEntity;
import io.canvasmc.noodle.database.repository.ProfileRepository;
import io.canvasmc.noodle.exception.ApiException;
import io.canvasmc.noodle.exception.ErrorCode;
import io.canvasmc.noodle.report.InvalidReportException;
import io.canvasmc.noodle.report.ReportFrame;
import io.canvasmc.noodle.settings.NoodleSettings;
import io.canvasmc.noodle.settings.SettingsService;
import io.canvasmc.noodle.storage.MissingBlobException;
import io.canvasmc.noodle.storage.ProfileStorage;
import io.canvasmc.noodle.util.KeyCodec;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.OptionalLong;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Blocking;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@NullMarked
@RequiredArgsConstructor
public class ProfileService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ProfileService.class);
    private static final String NOT_FOUND_MESSAGE = "No profile exists under this key";
    private static final long NO_BLOB = -1L;

    private final ProfileRepository profiles;
    private final ProfileStorage storage;
    private final SettingsService settings;
    private final KeyCodec keys;
    private final Clock clock;
    private final TransactionTemplate transactions;

    /**
     * Nothing is read from the body when the upload is refused for a setting or its length.
     *
     * @param userId null for an anonymous upload
     * @param length the declared length of the body
     * @return the key of the stored profile
     */
    @Blocking
    public String upload(
            final @Nullable Long userId,
            final @Nullable InetAddress address,
            final long length,
            final InputStream body
    ) throws ApiException {
        if (!this.settings.get(NoodleSettings.UPLOAD_ENABLED)) {
            throw new ApiException(ErrorCode.UPLOADS_DISABLED, "Uploads are disabled");
        }
        if (userId == null && !this.settings.get(NoodleSettings.UPLOAD_ANONYMOUS_ENABLED)) {
            throw new ApiException(ErrorCode.UPLOADS_DISABLED,
                    "Anonymous uploads are disabled, upload with an API token");
        }
        final long maxSize = this.settings.get(NoodleSettings.UPLOAD_MAX_SIZE_BYTES);
        if (length > maxSize) {
            throw new ApiException(ErrorCode.TOO_LARGE,
                    "The profile is larger than the limit of " + maxSize + " bytes");
        }
        if (length <= 0) {
            throw invalid("The report is empty");
        }
        final byte[] bytes = read(body, length);
        final Header header;
        try {
            header = ReportFrame.read(bytes);
        } catch (final InvalidReportException exception) {
            throw invalid(Objects.requireNonNullElse(exception.getMessage(), "The report can't be read"));
        }
        final long[] storedId = {NO_BLOB};
        try {
            return Objects.requireNonNull(this.transactions.execute((status) -> {
                final ProfileEntity profile = this.newProfile(userId, address, length, header);
                final long id = Objects.requireNonNull(this.profiles.save(profile).getId());
                final String key = this.keys.encode(id);
                this.storage.put(id, bytes);
                storedId[0] = id;
                return key;
            }));
        } catch (final RuntimeException exception) {
            if (storedId[0] != NO_BLOB) {
                this.deleteQuietly(storedId[0]);
            }
            throw exception;
        }
    }

    /**
     * Counts the view.
     *
     * @param key as it appears in a link
     */
    @Blocking
    public ProfileContent fetch(final String key) throws ApiException {
        final OptionalLong decoded = this.keys.decode(key);
        if (decoded.isEmpty()) {
            throw notFound();
        }
        final long id = decoded.getAsLong();
        final long size = Objects.requireNonNull(this.transactions.execute((status) -> {
            final ProfileEntity profile = this.profiles.findForUpdateById(id).orElseThrow(ProfileService::notFound);
            if (!profile.getExpiresAt().isAfter(this.clock.instant())) {
                throw notFound();
            }
            if (profile.getStorage() != this.storage.type()) {
                LOGGER.error("Profile {} is held by the storage '{}' but '{}' is in use", id,
                        profile.getStorage(), this.storage.type());
                throw notFound();
            }
            profile.setViews(profile.getViews() + 1);
            return profile.getSizeBytes();
        }));
        final Resource content;
        try {
            content = this.storage.get(id);
        } catch (final MissingBlobException exception) {
            LOGGER.error("Profile {} has a row but no blob", id, exception);
            throw notFound();
        }
        return new ProfileContent(size, content);
    }

    private ProfileEntity newProfile(
            final @Nullable Long userId,
            final @Nullable InetAddress address,
            final long length,
            final Header header
    ) {
        final Instant now = this.clock.instant();
        final ProfileEntity profile = new ProfileEntity();
        profile.setUploaderIp(address);
        profile.setSizeBytes(length);
        profile.setStorage(this.storage.type());
        profile.setPlatformName(header.getPlatformName());
        profile.setPlatformVersion(header.getPlatformVersion());
        profile.setMinecraftVersion(header.getMinecraftVersion());
        profile.setProfilerVersion(header.getProfilerVersion());
        profile.setStartedAt(Instant.ofEpochMilli(header.getStartEpochMillis()));
        profile.setDurationMicros(header.getDurationMicros());
        profile.setMode(header.getModeValue());
        profile.setViews(0L);
        profile.setCreatedAt(now);
        if (userId == null) {
            final Instant expiresAt = now.plus(this.settings.get(NoodleSettings.LIFETIME_ANONYMOUS));
            profile.setExpiresAt(expiresAt);
            profile.setHardExpiresAt(expiresAt);
        } else {
            profile.setExpiresAt(now.plus(this.settings.get(NoodleSettings.LIFETIME_REGISTERED)));
            profile.setHardExpiresAt(now.plus(this.settings.get(NoodleSettings.LIFETIME_HARD)));
        }
        return profile;
    }

    private void deleteQuietly(final long id) {
        try {
            this.storage.delete(id);
        } catch (final RuntimeException exception) {
            LOGGER.error("Could not delete the blob of profile {} after a failed upload", id, exception);
        }
    }

    private static byte[] read(final InputStream body, final long length) throws ApiException {
        final byte[] bytes;
        try {
            bytes = body.readNBytes((int) length);
        } catch (final IOException exception) {
            throw invalid("The body could not be read");
        }
        if (bytes.length < length) {
            throw invalid("The body is shorter than its declared Content-Length");
        }
        return bytes;
    }

    private static ApiException invalid(final String message) {
        return new ApiException(ErrorCode.INVALID_REPORT, message);
    }

    private static ApiException notFound() {
        return new ApiException(ErrorCode.NOT_FOUND, NOT_FOUND_MESSAGE);
    }

}
