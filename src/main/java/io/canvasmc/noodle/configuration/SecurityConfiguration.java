package io.canvasmc.noodle.configuration;

import io.canvasmc.noodle.exception.ErrorCode;
import io.canvasmc.noodle.security.ApiErrorWriter;
import io.canvasmc.noodle.security.authentication.AccountKind;
import io.canvasmc.noodle.security.authorization.Permission;
import io.canvasmc.noodle.security.filter.ApiTokenFilter;
import io.canvasmc.noodle.security.filter.IpBlockFilter;
import io.canvasmc.noodle.security.filter.SessionAccountFilter;
import io.canvasmc.noodle.security.oauth2.GithubUserService;
import io.canvasmc.noodle.security.oauth2.LoginFailureHandler;
import io.canvasmc.noodle.security.oauth2.LoginSuccessHandler;
import io.canvasmc.noodle.service.AdminService;
import io.canvasmc.noodle.service.IpBlockService;
import io.canvasmc.noodle.service.TokenService;
import io.canvasmc.noodle.service.UserService;
import io.canvasmc.noodle.settings.SettingsService;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.web.filter.CorsFilter;

@Configuration
@NullMarked
@RequiredArgsConstructor
public class SecurityConfiguration {

    private static final String AUTHENTICATION_PATH = "/v1/authentication";
    private static final String ADMIN_PATH = "/v1/admin";
    private static final String GITHUB = "github";
    private static final String GITHUB_LOGIN_PATH = AUTHENTICATION_PATH + "/" + GITHUB;
    private static final String GITHUB_CALLBACK_PATH = GITHUB_LOGIN_PATH + "/callback";

    private final ApiErrorWriter errors;
    private final UserService users;
    private final TokenService tokens;
    private final AdminService admins;
    private final IpBlockService ipBlocks;
    private final SettingsService settings;
    private final Clock clock;
    private final GithubUserService githubUsers;
    private final LoginSuccessHandler loginSuccess;
    private final LoginFailureHandler loginFailure;
    private final ClientRegistrationRepository registrations;

    @Bean
    public SecurityFilterChain filterChain(final HttpSecurity http) {
        return http
                .cors(Customizer.withDefaults())
                // the CORS filter refuses writes from any origin but the viewer
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                // would start a session to remember the request that was refused
                .requestCache(AbstractHttpConfigurer::disable)
                .oauth2Login((login) -> login
                        // keeps Spring's generated login page away
                        .loginPage(GITHUB_LOGIN_PATH)
                        .authorizationEndpoint((endpoint) -> endpoint.authorizationRequestResolver(this.githubLogin()))
                        .redirectionEndpoint((endpoint) -> endpoint.baseUri(GITHUB_CALLBACK_PATH))
                        .userInfoEndpoint((endpoint) -> endpoint.userService(this.githubUsers::loadUser))
                        .successHandler(this.loginSuccess)
                        .failureHandler(this.loginFailure))
                .addFilterAfter(new IpBlockFilter(this.ipBlocks, this.errors), CorsFilter.class)
                .addFilterBefore(new SessionAccountFilter(this.users, this.admins, this.settings, this.clock),
                        AuthorizationFilter.class)
                .addFilterBefore(new ApiTokenFilter(this.tokens, this.errors), AuthorizationFilter.class)
                .authorizeHttpRequests((requests) -> requests
                        .requestMatchers("/v1/me", "/v1/me/**").hasRole(AccountKind.USER.name())
                        .requestMatchers(ADMIN_PATH + "/authentication/login").permitAll()
                        .requestMatchers(ADMIN_PATH + "/metrics/**").hasAuthority(Permission.METRICS_VIEW.name())
                        .requestMatchers(ADMIN_PATH + "/settings/**").hasAuthority(Permission.SETTINGS_EDIT.name())
                        .requestMatchers(ADMIN_PATH + "/profiles/**").hasAuthority(Permission.PROFILES_DELETE.name())
                        .requestMatchers(ADMIN_PATH + "/users/**").hasAuthority(Permission.USERS_MANAGE.name())
                        .requestMatchers(ADMIN_PATH + "/ip-blocks/**").hasAuthority(Permission.IP_BLOCKS_MANAGE.name())
                        .requestMatchers(ADMIN_PATH + "/admins/**").hasAuthority(Permission.ADMINS_MANAGE.name())
                        .requestMatchers(ADMIN_PATH + "/**").hasRole(AccountKind.ADMIN.name())
                        .requestMatchers(AUTHENTICATION_PATH + "/session").authenticated()
                        .anyRequest().permitAll())
                .exceptionHandling((handling) -> handling
                        .authenticationEntryPoint((_, response, _) ->
                                this.errors.write(response, ErrorCode.UNAUTHENTICATED, "Log in first"))
                        .accessDeniedHandler((_, response, _) ->
                                this.errors.write(response, ErrorCode.FORBIDDEN, "Not allowed")))
                .build();
    }

    // Spring's resolver takes every path under /v1/authentication for a login and fails on the ones that aren't
    private OAuth2AuthorizationRequestResolver githubLogin() {
        final DefaultOAuth2AuthorizationRequestResolver resolver =
                new DefaultOAuth2AuthorizationRequestResolver(this.registrations, AUTHENTICATION_PATH);
        return new OAuth2AuthorizationRequestResolver() {
            @Override
            public @Nullable OAuth2AuthorizationRequest resolve(final HttpServletRequest request) {
                return GITHUB_LOGIN_PATH.equals(request.getRequestURI()) ? resolver.resolve(request) : null;
            }

            @Override
            public @Nullable OAuth2AuthorizationRequest resolve(final HttpServletRequest request,
                    final String registrationId) {
                return resolver.resolve(request, registrationId);
            }
        };
    }

}
