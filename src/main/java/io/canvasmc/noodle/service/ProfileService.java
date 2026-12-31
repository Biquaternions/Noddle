package io.canvasmc.noodle.service;

import io.canvasmc.amethyst.proto.Header;
import io.canvasmc.noodle.database.entity.ProfileEntity;
import io.canvasmc.noodle.database.repository.ProfileRepository;
import io.canvasmc.noodle.database.repository.UserRepository;
import io.canvasmc.noodle.exception.ApiException;
import io.canvasmc.noodle.exception.ErrorCode;
import io.canvasmc.noodle.report.InvalidReportException;
import io.canvasmc.noodle.report.ReportFrame;
import io.canvasmc.noodle.settings.NoodleSettings;
import io.canvasmc.noodle.settings.SettingsService;
import io.canvasmc.noodle.storage.MissingBlobException;
import io.canvasmc.noodle.storage.ProfileStorage;
import io.canvasmc.noodle.types.ProfileContent;
import io.canvasmc.noodle.types.ProfilePage;
import io.canvasmc.noodle.util.KeyCodec;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalLong;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Blocking;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.KeysetScrollPosition;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.ScrollPosition;
import org.springframework.data.domain.Window;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@NullMarked
@RequiredArgsConstructor
public class ProfileService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ProfileService.class);
    private static final String NOT_FOUND_MESSAGE = "No profile exists under this key";
    private static final int DELETE_BATCH_SIZE = 100;

    private final ProfileRepository profiles;
    private final ProfileStorage storage;
    private final SettingsService settings;
    private final KeyCodec keys;
    private final Clock clock;
    private final UserRepository users;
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
        // the row first: one left without a blob is removed when it expires, a blob without a row never is
        final long id = Objects.requireNonNull(
                this.profiles.save(this.newProfile(userId, address, length, header)).getId());
        try {
            final String key = this.keys.encode(id);
            this.storage.put(id, bytes);
            return key;
        } catch (final RuntimeException exception) {
            this.deleteRowQuietly(id);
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

    /**
     * The user's profiles that haven't expired, newest first.
     *
     * @param cursor {@link ProfilePage#nextCursor} of the page before, null for the first page
     */
    @Blocking
    public ProfilePage listOf(final long userId, final @Nullable String cursor, final int limit) throws ApiException {
        final KeysetScrollPosition position;
        if (cursor == null) {
            position = ScrollPosition.keyset();
        } else {
            final OptionalLong before = this.keys.decode(cursor);
            if (before.isEmpty()) {
                throw new ApiException(ErrorCode.INVALID_REQUEST, "The cursor is not valid");
            }
            position = ScrollPosition.forward(Map.of("id", before.getAsLong()));
        }
        final Window<ProfileEntity> page = this.profiles.findByUserIdAndExpiresAtAfterOrderByIdDesc(
                userId, this.clock.instant(), position, Limit.of(limit));
        if (!page.hasNext()) {
            return new ProfilePage(page.getContent(), null);
        }
        final long last = Objects.requireNonNull(page.getContent().getLast().getId());
        return new ProfilePage(page.getContent(), this.keys.encode(last));
    }

    /**
     * Moves the expiry to {@code lifetime.registered} from now, at most to the hard expiry.
     */
    @Blocking
    public ProfileEntity extend(final long userId, final String key) throws ApiException {
        final ProfileEntity profile = this.ownProfile(userId, key);
        final Instant now = this.clock.instant();
        if (!profile.getExpiresAt().isAfter(now)) {
            throw notFound();
        }
        final Instant extended = now.plus(this.settings.get(NoodleSettings.LIFETIME_REGISTERED));
        profile.setExpiresAt(extended.isBefore(profile.getHardExpiresAt()) ? extended : profile.getHardExpiresAt());
        return this.profiles.save(profile);
    }

    @Blocking
    public void delete(final long userId, final String key) throws ApiException {
        this.deleteStored(this.ownProfile(userId, key));
    }

    @Blocking
    public void deleteAllOf(final long userId) {
        while (true) {
            final List<ProfileEntity> batch = this.profiles.findByUserId(userId, Limit.of(DELETE_BATCH_SIZE));
            if (batch.isEmpty()) {
                return;
            }
            for (final ProfileEntity profile : batch) {
                this.deleteStored(profile);
            }
        }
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
        if (userId != null) {
            profile.setUser(this.users.getReferenceById(userId));
        }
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

    private ProfileEntity ownProfile(final long userId, final String key) throws ApiException {
        final OptionalLong decoded = this.keys.decode(key);
        if (decoded.isEmpty()) {
            throw notFound();
        }
        return this.profiles.findByIdAndUserId(decoded.getAsLong(), userId).orElseThrow(ProfileService::notFound);
    }

    private void deleteStored(final ProfileEntity profile) {
        final long id = Objects.requireNonNull(profile.getId());
        if (profile.getStorage() == this.storage.type()) {
            this.storage.delete(id);
        }
        this.profiles.deleteById(id);
    }

    private void deleteRowQuietly(final long id) {
        try {
            this.profiles.deleteById(id);
        } catch (final RuntimeException exception) {
            LOGGER.error("Could not delete the row of profile {} after a failed upload", id, exception);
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
