package io.canvasmc.noodle.security.oauth2;

import io.canvasmc.noodle.configuration.properties.NoodleProperties;
import io.canvasmc.noodle.security.AccountSessions;
import io.canvasmc.noodle.security.authentication.AccountKind;
import io.canvasmc.noodle.security.authentication.AccountPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

@Component
@NullMarked
@RequiredArgsConstructor
public class LoginSuccessHandler implements AuthenticationSuccessHandler {

    public static final String PANEL_PATH = "/panel";

    private final AccountSessions sessions;
    private final NoodleProperties properties;

    /**
     * Replaces the GitHub login in the session with the account and sends the browser to the viewer's panel.
     */
    @Override
    public void onAuthenticationSuccess(final HttpServletRequest request, final HttpServletResponse response,
            final Authentication authentication) throws IOException {
        if (!(authentication.getPrincipal() instanceof GithubUser(long userId))) {
            throw new IllegalStateException("A GitHub login finished without its user");
        }
        this.sessions.start(request, response, new AccountPrincipal(AccountKind.USER, userId));
        response.sendRedirect(this.properties.viewerUrl() + PANEL_PATH);
    }

}
