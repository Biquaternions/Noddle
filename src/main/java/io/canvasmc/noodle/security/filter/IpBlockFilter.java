package io.canvasmc.noodle.security.filter;

import io.canvasmc.noodle.exception.ErrorCode;
import io.canvasmc.noodle.security.ApiErrorWriter;
import io.canvasmc.noodle.service.IpBlockService;
import io.canvasmc.noodle.util.AddressUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.InetAddress;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Refuses every request of a blocked address except the health check.
 */
@NullMarked
@RequiredArgsConstructor
public class IpBlockFilter extends OncePerRequestFilter {

    private final IpBlockService blocks;
    private final ApiErrorWriter errors;

    @Override
    protected boolean shouldNotFilter(final HttpServletRequest request) {
        return "/v1/health".equals(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(final HttpServletRequest request, final HttpServletResponse response,
            final FilterChain chain) throws ServletException, IOException {
        final InetAddress address = AddressUtil.canonical(request.getRemoteAddr());
        if (address != null && this.blocks.isBlocked(address)) {
            this.errors.write(response, ErrorCode.IP_BLOCKED, "This address is blocked");
            return;
        }
        chain.doFilter(request, response);
    }

}
