package io.canvasmc.noodle.controller;

import io.canvasmc.noodle.database.entity.ApiTokenEntity;
import io.canvasmc.noodle.database.entity.ProfileEntity;
import io.canvasmc.noodle.database.entity.UserEntity;
import io.canvasmc.noodle.exception.ApiException;
import io.canvasmc.noodle.model.request.CreateTokenRequest;
import io.canvasmc.noodle.model.response.AccountResponse;
import io.canvasmc.noodle.model.response.CreatedTokenResponse;
import io.canvasmc.noodle.model.response.ProfilePageResponse;
import io.canvasmc.noodle.model.response.ProfileResponse;
import io.canvasmc.noodle.model.response.TokenResponse;
import io.canvasmc.noodle.security.authentication.AccountPrincipal;
import io.canvasmc.noodle.service.ProfileService;
import io.canvasmc.noodle.service.TokenService;
import io.canvasmc.noodle.service.UserService;
import io.canvasmc.noodle.types.CreatedToken;
import io.canvasmc.noodle.types.ProfilePage;
import io.canvasmc.noodle.util.KeyCodec;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * What a logged-in user does with their own account. Every path needs a user session.
 */
@RestController
@RequestMapping("/v1/me")
@NullMarked
@RequiredArgsConstructor
public class MeController {

    static final String DEFAULT_PAGE_SIZE = "20";
    static final int MAX_PAGE_SIZE = 100;

    private final UserService users;
    private final ProfileService profiles;
    private final TokenService tokens;
    private final KeyCodec keys;

    @GetMapping
    public ResponseEntity<AccountResponse> account(final @AuthenticationPrincipal AccountPrincipal principal)
            throws ApiException {
        final UserEntity user = this.users.get(principal.id());
        return ResponseEntity.ok(new AccountResponse(user.getLogin(), user.getAvatarUrl(), user.getCreatedAt()));
    }

    /**
     * Deactivates the account and answers 204.
     */
    @DeleteMapping
    public ResponseEntity<Void> deactivate(final @AuthenticationPrincipal AccountPrincipal principal)
            throws ApiException {
        this.users.deactivate(principal.id());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/profiles")
    public ResponseEntity<ProfilePageResponse> profiles(
            final @AuthenticationPrincipal AccountPrincipal principal,
            final @RequestParam(required = false) @Nullable String cursor,
            final @RequestParam(defaultValue = DEFAULT_PAGE_SIZE) @Min(1) @Max(MAX_PAGE_SIZE) int limit
    ) throws ApiException {
        final ProfilePage page = this.profiles.listOf(principal.id(), cursor, limit);
        final List<ProfileResponse> profiles = page.profiles().stream().map(this::toResponse).toList();
        return ResponseEntity.ok(new ProfilePageResponse(profiles, page.nextCursor()));
    }

    @PostMapping("/profiles/{key}/extend")
    public ResponseEntity<ProfileResponse> extend(
            final @AuthenticationPrincipal AccountPrincipal principal,
            final @PathVariable String key
    ) throws ApiException {
        return ResponseEntity.ok(this.toResponse(this.profiles.extend(principal.id(), key)));
    }

    @DeleteMapping("/profiles/{key}")
    public ResponseEntity<Void> deleteProfile(
            final @AuthenticationPrincipal AccountPrincipal principal,
            final @PathVariable String key
    ) throws ApiException {
        this.profiles.delete(principal.id(), key);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/tokens")
    public ResponseEntity<List<TokenResponse>> tokens(final @AuthenticationPrincipal AccountPrincipal principal) {
        final List<TokenResponse> tokens = this.tokens.list(principal.id()).stream()
                .map((token) -> new TokenResponse(Objects.requireNonNull(token.getId()), token.getName(),
                        token.getHint(), token.getCreatedAt(), token.getLastUsedAt()))
                .toList();
        return ResponseEntity.ok(tokens);
    }

    /**
     * Answers 201. This is the only time the token itself is shown.
     */
    @PostMapping("/tokens")
    public ResponseEntity<CreatedTokenResponse> createToken(
            final @AuthenticationPrincipal AccountPrincipal principal,
            final @Valid @RequestBody CreateTokenRequest request
    ) throws ApiException {
        final CreatedToken created = this.tokens.create(principal.id(), request.name());
        final ApiTokenEntity token = created.token();
        return ResponseEntity.status(HttpStatus.CREATED).body(new CreatedTokenResponse(
                Objects.requireNonNull(token.getId()), token.getName(), token.getHint(), token.getCreatedAt(),
                created.secret()));
    }

    @DeleteMapping("/tokens/{id}")
    public ResponseEntity<Void> revokeToken(
            final @AuthenticationPrincipal AccountPrincipal principal,
            final @PathVariable long id
    ) throws ApiException {
        this.tokens.revoke(principal.id(), id);
        return ResponseEntity.noContent().build();
    }

    private ProfileResponse toResponse(final ProfileEntity profile) {
        return new ProfileResponse(
                this.keys.encode(Objects.requireNonNull(profile.getId())),
                profile.getPlatformName(),
                profile.getPlatformVersion(),
                profile.getMinecraftVersion(),
                profile.getProfilerVersion(),
                profile.getStartedAt(),
                profile.getDurationMicros(),
                profile.getMode(),
                profile.getSizeBytes(),
                profile.getViews(),
                profile.getCreatedAt(),
                profile.getExpiresAt(),
                profile.getHardExpiresAt()
        );
    }

}
