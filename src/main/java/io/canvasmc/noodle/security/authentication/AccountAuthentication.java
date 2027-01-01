package io.canvasmc.noodle.security.authentication;

import io.canvasmc.noodle.security.authorization.Permission;
import java.util.Set;
import java.util.stream.Stream;
import org.jspecify.annotations.NullMarked;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

@NullMarked
public final class AccountAuthentication extends AbstractAuthenticationToken {

    private final AccountPrincipal principal;

    public AccountAuthentication(final AccountPrincipal principal) {
        this(principal, Set.of());
    }

    public AccountAuthentication(final AccountPrincipal principal, final Set<Permission> permissions) {
        super(Stream.concat(Stream.of("ROLE_" + principal.kind().name()), permissions.stream().map(Permission::name))
                .map(SimpleGrantedAuthority::new)
                .toList());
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
