package io.canvasmc.noodle.controller;

import io.canvasmc.noodle.database.entity.UserEntity;
import io.canvasmc.noodle.exception.ApiException;
import io.canvasmc.noodle.model.response.SessionResponse;
import io.canvasmc.noodle.security.authentication.AccountPrincipal;
import io.canvasmc.noodle.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.Locale;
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

    @GetMapping("/session")
    public ResponseEntity<SessionResponse> session(final @AuthenticationPrincipal AccountPrincipal principal)
            throws ApiException {
        final UserEntity user = this.users.get(principal.id());
        final String kind = principal.kind().name().toLowerCase(Locale.ROOT);
        return ResponseEntity.ok(new SessionResponse(kind, user.getLogin(), user.getAvatarUrl()));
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
