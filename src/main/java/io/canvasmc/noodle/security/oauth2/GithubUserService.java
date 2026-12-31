package io.canvasmc.noodle.security.oauth2;

import io.canvasmc.noodle.exception.ApiException;
import io.canvasmc.noodle.exception.ErrorCode;
import io.canvasmc.noodle.service.UserService;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.stereotype.Component;

@Component
@NullMarked
@RequiredArgsConstructor
public class GithubUserService implements OAuth2UserService<OAuth2UserRequest, GithubUser> {

    private final UserService users;
    private final DefaultOAuth2UserService github = new DefaultOAuth2UserService();

    /**
     * Asks GitHub who logged in and finds or creates the account.
     */
    @Override
    public GithubUser loadUser(final OAuth2UserRequest request) throws OAuth2AuthenticationException {
        final Map<String, Object> attributes = this.github.loadUser(request).getAttributes();
        if (!(attributes.get("id") instanceof final Number id)
                || !(attributes.get("login") instanceof final String login)) {
            throw new OAuth2AuthenticationException(new OAuth2Error(LoginError.LOGIN_FAILED.code()));
        }
        final String avatarUrl = attributes.get("avatar_url") instanceof final String url ? url : null;
        final long userId;
        try {
            userId = this.users.login(id.longValue(), login, avatarUrl);
        } catch (final ApiException exception) {
            if (exception.code() == ErrorCode.ACCOUNT_DISABLED) {
                throw new OAuth2AuthenticationException(new OAuth2Error(LoginError.ACCOUNT_BANNED.code()));
            }
            throw exception;
        }
        return new GithubUser(userId);
    }

}
