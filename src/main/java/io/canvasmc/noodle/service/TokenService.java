package io.canvasmc.noodle.service;

import io.canvasmc.noodle.database.entity.ApiTokenEntity;
import io.canvasmc.noodle.database.entity.UserStatus;
import io.canvasmc.noodle.database.repository.ApiTokenRepository;
import io.canvasmc.noodle.database.repository.UserRepository;
import io.canvasmc.noodle.exception.ApiException;
import io.canvasmc.noodle.exception.ErrorCode;
import io.canvasmc.noodle.settings.NoodleSettings;
import io.canvasmc.noodle.settings.SettingsService;
import io.canvasmc.noodle.types.CreatedToken;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Blocking;
import org.jspecify.annotations.NullMarked;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * API tokens are {@code amy_} and 32 random bytes in base64url. Only their SHA-256 is stored.
 */
@Service
@NullMarked
@RequiredArgsConstructor
public class TokenService {

    private static final String PREFIX = "amy_";

    private static final int TOKEN_BYTES = 32;
    private static final int HINT_LENGTH = 4;

    private final ApiTokenRepository tokens;
    private final UserRepository users;
    private final SettingsService settings;
    private final Clock clock;
    private final TransactionTemplate transactions;
    private final SecureRandom random = new SecureRandom();

    /**
     * @throws ApiException {@code TOKEN_LIMIT} when the user already has {@code tokens.max-per-user}
     */
    @Blocking
    public CreatedToken create(final long userId, final String name) throws ApiException {
        final int max = this.settings.get(NoodleSettings.TOKENS_MAX_PER_USER);
        if (this.tokens.countByUserId(userId) >= max) {
            throw new ApiException(ErrorCode.TOKEN_LIMIT, "An account can have at most " + max + " API tokens");
        }
        final byte[] random = new byte[TOKEN_BYTES];
        this.random.nextBytes(random);
        final String token = PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(random);
        final ApiTokenEntity entity = new ApiTokenEntity();
        entity.setUser(this.users.getReferenceById(userId));
        entity.setName(name.strip());
        entity.setTokenHash(hash(token));
        entity.setHint(token.substring(token.length() - HINT_LENGTH));
        entity.setCreatedAt(this.clock.instant());
        return new CreatedToken(this.tokens.save(entity), token);
    }

    @Blocking
    public List<ApiTokenEntity> list(final long userId) {
        return this.tokens.findByUserIdOrderByIdAsc(userId);
    }

    @Blocking
    public void revoke(final long userId, final long tokenId) throws ApiException {
        final ApiTokenEntity token = this.tokens.findByIdAndUserId(tokenId, userId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "No API token exists under this id"));
        this.tokens.delete(token);
    }

    /**
     * Records the use.
     *
     * @return the id of the token's user
     * @throws ApiException {@code INVALID_TOKEN} for a token that doesn't exist, {@code ACCOUNT_DISABLED} when its
     *                      user isn't active
     */
    @Blocking
    public long authenticate(final String token) throws ApiException {
        if (!token.startsWith(PREFIX)) {
            throw invalidToken();
        }
        final String hash = hash(token);
        return Objects.requireNonNull(this.transactions.execute((status) -> {
            final ApiTokenEntity entity =
                    this.tokens.findByTokenHash(hash).orElseThrow(TokenService::invalidToken);
            if (entity.getUser().getStatus() != UserStatus.ACTIVE) {
                throw new ApiException(ErrorCode.ACCOUNT_DISABLED, "The account of this API token is not active");
            }
            entity.setLastUsedAt(this.clock.instant());
            this.tokens.save(entity);
            return Objects.requireNonNull(entity.getUser().getId());
        }));
    }

    private static String hash(final String token) {
        try {
            final byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (final NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    private static ApiException invalidToken() {
        return new ApiException(ErrorCode.INVALID_TOKEN, "The API token is not valid");
    }

}
