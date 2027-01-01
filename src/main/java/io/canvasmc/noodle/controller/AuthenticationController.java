package io.canvasmc.noodle.controller;

import io.canvasmc.noodle.database.entity.AdminEntity;
import io.canvasmc.noodle.database.entity.UserEntity;
import io.canvasmc.noodle.exception.ApiException;
import io.canvasmc.noodle.model.response.SessionResponse;
import io.canvasmc.noodle.security.authentication.AccountKind;
import io.canvasmc.noodle.security.authentication.AccountPrincipal;
import io.canvasmc.noodle.service.AdminService;
import io.canvasmc.noodle.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.Locale;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The GitHub login itself, {@code GET /v1/authentication/github} and its callback, is handled by Spring Security.
 */
@RestController
@RequestMapping("/v1/authentication")
@NullMarked
@RequiredArgsConstructor
public class AuthenticationController {

    private final UserService users;
    private final AdminService admins;

    @GetMapping("/session")
    public ResponseEntity<SessionResponse> session(final @AuthenticationPrincipal AccountPrincipal principal)
            throws ApiException {
        final String kind = principal.kind().name().toLowerCase(Locale.ROOT);
        if (principal.kind() == AccountKind.ADMIN) {
            final AdminEntity admin = this.admins.get(principal.id());
            return ResponseEntity.ok(new SessionResponse(kind, admin.getUsername(), null,
                    this.admins.permissionsOf(admin)));
        }
        final UserEntity user = this.users.get(principal.id());
        return ResponseEntity.ok(new SessionResponse(kind, user.getLogin(), user.getAvatarUrl(), Set.of()));
    }

    /**
     * Answers 204, also without a session.
     */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(final HttpServletRequest request) {
        final HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
        return ResponseEntity.noContent().build();
    }

}
