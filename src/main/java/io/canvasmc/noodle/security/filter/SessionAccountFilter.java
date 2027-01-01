package io.canvasmc.noodle.security.filter;

import io.canvasmc.noodle.database.entity.AdminEntity;
import io.canvasmc.noodle.security.authentication.AccountAuthentication;
import io.canvasmc.noodle.security.authentication.AccountKind;
import io.canvasmc.noodle.security.authentication.AccountPrincipal;
import io.canvasmc.noodle.service.AdminService;
import io.canvasmc.noodle.service.UserService;
import io.canvasmc.noodle.settings.NoodleSettings;
import io.canvasmc.noodle.settings.SettingsService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Drops the login of a session that is older than {@code session.absolute} or whose account is no longer active. The
 * request goes on without a login.
 */
@NullMarked
@RequiredArgsConstructor
public class SessionAccountFilter extends OncePerRequestFilter {

    private final UserService users;
    private final AdminService admins;
    private final SettingsService settings;
    private final Clock clock;

    @Override
    protected void doFilterInternal(final HttpServletRequest request, final HttpServletResponse response,
            final FilterChain chain) throws ServletException, IOException {
        final Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof final AccountAuthentication account
                && account.getPrincipal().kind() == AccountKind.USER) {
            final HttpSession session = request.getSession(false);
            if (session == null || this.isExpired(session) || !this.users.isActive(account.getPrincipal().id())) {
                if (session != null) {
                    session.invalidate();
                }
                SecurityContextHolder.clearContext();
            }
        } else if (authentication instanceof final AccountAuthentication account
                && account.getPrincipal().kind() == AccountKind.ADMIN) {
            this.applyAdmin(request, account.getPrincipal());
        }
        chain.doFilter(request, response);
    }

    private void applyAdmin(final HttpServletRequest request, final AccountPrincipal principal) {
        final HttpSession session = request.getSession(false);
        final Optional<AdminEntity> admin =
                session == null || this.isExpired(session) ? Optional.empty() : this.admins.findEnabled(principal.id());
        if (admin.isEmpty()) {
            if (session != null) {
                session.invalidate();
            }
            SecurityContextHolder.clearContext();
            return;
        }
        // the session only names the admin; the permissions are read for every request and never stored
        final SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new AccountAuthentication(principal, this.admins.permissionsOf(admin.get())));
        SecurityContextHolder.setContext(context);
    }

    private boolean isExpired(final HttpSession session) {
        final Instant end = Instant.ofEpochMilli(session.getCreationTime())
                .plus(this.settings.get(NoodleSettings.SESSION_ABSOLUTE));
        return !end.isAfter(this.clock.instant());
    }

}
