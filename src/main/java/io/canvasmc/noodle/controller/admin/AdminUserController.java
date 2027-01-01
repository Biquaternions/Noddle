package io.canvasmc.noodle.controller.admin;

import io.canvasmc.noodle.database.entity.UserEntity;
import io.canvasmc.noodle.database.entity.UserStatus;
import io.canvasmc.noodle.exception.ApiException;
import io.canvasmc.noodle.exception.ErrorCode;
import io.canvasmc.noodle.model.request.BanRequest;
import io.canvasmc.noodle.model.response.UserPageResponse;
import io.canvasmc.noodle.model.response.UserResponse;
import io.canvasmc.noodle.security.authentication.AccountPrincipal;
import io.canvasmc.noodle.service.ProfileService;
import io.canvasmc.noodle.service.UserService;
import io.canvasmc.noodle.types.UserPage;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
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

@RestController
@RequestMapping("/v1/admin/users")
@NullMarked
@RequiredArgsConstructor
public class AdminUserController {

    private final UserService users;
    private final ProfileService profiles;

    @GetMapping
    public ResponseEntity<UserPageResponse> search(
            final @RequestParam(required = false) @Nullable String query,
            final @RequestParam(required = false) @Nullable String status,
            final @RequestParam(required = false) @Nullable Long cursor,
            final @RequestParam(defaultValue = "50") @Min(1) @Max(100) int limit
    ) throws ApiException {
        final UserPage page = this.users.search(query, status == null ? null : parseStatus(status), cursor, limit);
        final List<UserResponse> users = page.users().stream().map(AdminUserController::toResponse).toList();
        return ResponseEntity.ok(new UserPageResponse(users, page.nextCursor()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<UserResponse> get(final @PathVariable long id) throws ApiException {
        return ResponseEntity.ok(toResponse(this.users.get(id)));
    }

    @PostMapping("/{id}/ban")
    public ResponseEntity<UserResponse> ban(
            final @AuthenticationPrincipal AccountPrincipal principal,
            final @PathVariable long id,
            final @Valid @RequestBody BanRequest request
    ) throws ApiException {
        this.users.ban(id, request.reason(), request.deleteProfiles(), principal.id());
        return ResponseEntity.ok(toResponse(this.users.get(id)));
    }

    @PostMapping("/{id}/unban")
    public ResponseEntity<UserResponse> unban(final @PathVariable long id) throws ApiException {
        this.users.unban(id);
        return ResponseEntity.ok(toResponse(this.users.get(id)));
    }

    @DeleteMapping("/{id}/profiles")
    public ResponseEntity<Void> deleteProfiles(final @PathVariable long id) throws ApiException {
        this.users.get(id);
        this.profiles.deleteAllOf(id);
        return ResponseEntity.noContent().build();
    }

    private static UserStatus parseStatus(final String status) throws ApiException {
        try {
            return UserStatus.valueOf(status.toUpperCase(Locale.ROOT));
        } catch (final IllegalArgumentException exception) {
            throw new ApiException(ErrorCode.INVALID_REQUEST, "No such status: " + status);
        }
    }

    private static UserResponse toResponse(final UserEntity user) {
        return new UserResponse(
                Objects.requireNonNull(user.getId()),
                user.getGithubId(),
                user.getLogin(),
                user.getAvatarUrl(),
                user.getStatus().name().toLowerCase(Locale.ROOT),
                user.getStatusChangedAt(),
                user.getStatusReason(),
                user.getCreatedAt(),
                user.getLastLoginAt()
        );
    }

}
