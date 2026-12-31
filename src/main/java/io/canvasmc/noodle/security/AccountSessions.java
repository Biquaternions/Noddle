package io.canvasmc.noodle.security;

import io.canvasmc.noodle.security.authentication.AccountAuthentication;
import io.canvasmc.noodle.security.authentication.AccountPrincipal;
import io.canvasmc.noodle.settings.NoodleSettings;
import io.canvasmc.noodle.settings.SettingsService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Blocking;
import org.jspecify.annotations.NullMarked;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.stereotype.Component;

@Component
@NullMarked
@RequiredArgsConstructor
public class AccountSessions {

    private final FindByIndexNameSessionRepository<? extends Session> sessions;
    private final SettingsService settings;
    private final HttpSessionSecurityContextRepository contexts = new HttpSessionSecurityContextRepository();

    /**
     * Makes the session of this request the login of the account, with the idle timeout of {@code session.idle}.
     */
    @Blocking
    public void start(final HttpServletRequest request, final HttpServletResponse response,
            final AccountPrincipal principal) {
        final SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new AccountAuthentication(principal));
        SecurityContextHolder.setContext(context);
        this.contexts.saveContext(context, request, response);
        final long idle = this.settings.get(NoodleSettings.SESSION_IDLE).toSeconds();
        request.getSession().setMaxInactiveInterval((int) Math.min(idle, Integer.MAX_VALUE));
    }

    /**
     * Ends every session of the account, on every device.
     */
    @Blocking
    public void endAll(final AccountPrincipal principal) {
        for (final String id : this.sessions.findByPrincipalName(principal.name()).keySet()) {
            this.sessions.deleteById(id);
        }
    }

}
