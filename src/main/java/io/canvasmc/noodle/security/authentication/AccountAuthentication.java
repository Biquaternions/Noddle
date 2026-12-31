package io.canvasmc.noodle.security.authentication;

import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

@NullMarked
public final class AccountAuthentication extends AbstractAuthenticationToken {

    private final AccountPrincipal principal;

    public AccountAuthentication(final AccountPrincipal principal) {
        super(List.of(new SimpleGrantedAuthority("ROLE_" + principal.kind().name())));
        this.principal = principal;
        this.setAuthenticated(true);
    }

    @Override
    public AccountPrincipal getPrincipal() {
        return this.principal;
    }

    @Override
    public Object getCredentials() {
        return "";
    }

    @Override
    public String getName() {
        return this.principal.name();
    }

}
