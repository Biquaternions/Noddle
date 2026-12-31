package io.canvasmc.noodle.security.oauth2;

import io.canvasmc.noodle.configuration.properties.NoodleProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

@Component
@NullMarked
@RequiredArgsConstructor
public class LoginFailureHandler implements AuthenticationFailureHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(LoginFailureHandler.class);

    private final NoodleProperties properties;

    /**
     * Sends the browser to the viewer's panel with the {@link LoginError} in {@code ?error=}.
     */
    @Override
    public void onAuthenticationFailure(final HttpServletRequest request, final HttpServletResponse response,
            final AuthenticationException exception) throws IOException {
        LOGGER.debug("A GitHub login failed", exception);
        final LoginError error = exception instanceof final OAuth2AuthenticationException oauth
                && LoginError.ACCOUNT_BANNED.code().equals(oauth.getError().getErrorCode())
                ? LoginError.ACCOUNT_BANNED
                : LoginError.LOGIN_FAILED;
        final HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        response.sendRedirect(this.properties.viewerUrl() + LoginSuccessHandler.PANEL_PATH + "?error=" + error.code());
    }

}
