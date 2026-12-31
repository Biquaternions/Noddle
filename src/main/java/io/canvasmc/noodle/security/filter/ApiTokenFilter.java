package io.canvasmc.noodle.security.filter;

import io.canvasmc.noodle.exception.ApiException;
import io.canvasmc.noodle.security.ApiErrorWriter;
import io.canvasmc.noodle.security.authentication.AccountAuthentication;
import io.canvasmc.noodle.security.authentication.AccountKind;
import io.canvasmc.noodle.security.authentication.AccountPrincipal;
import io.canvasmc.noodle.service.TokenService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Makes an upload with {@code Authorization: Bearer} act as the token's user, for this request only.
 */
@NullMarked
@RequiredArgsConstructor
public class ApiTokenFilter extends OncePerRequestFilter {

    private static final String SCHEME = "Bearer ";

    private final TokenService tokens;
    private final ApiErrorWriter errors;

    @Override
    protected boolean shouldNotFilter(final HttpServletRequest request) {
        return !("POST".equals(request.getMethod()) && "/v1/profiles".equals(request.getRequestURI()));
    }

    @Override
    protected void doFilterInternal(final HttpServletRequest request, final HttpServletResponse response,
            final FilterChain chain) throws ServletException, IOException {
        final String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization == null || !authorization.regionMatches(true, 0, SCHEME, 0, SCHEME.length())) {
            chain.doFilter(request, response);
            return;
        }
        final long userId;
        try {
            userId = this.tokens.authenticate(authorization.substring(SCHEME.length()).strip());
        } catch (final ApiException exception) {
            this.errors.write(response, exception.code(), exception.getMessage());
            return;
        }
        final SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new AccountAuthentication(new AccountPrincipal(AccountKind.USER, userId)));
        SecurityContextHolder.setContext(context);
        try {
            chain.doFilter(request, response);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

}
