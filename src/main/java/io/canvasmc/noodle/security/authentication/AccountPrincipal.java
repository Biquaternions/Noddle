package io.canvasmc.noodle.security.authentication;

import java.io.Serializable;
import java.util.Locale;
import org.jspecify.annotations.NullMarked;

/**
 * Who a request acts as. Stored in the session, so it only names the account.
 */
@NullMarked
public record AccountPrincipal(AccountKind kind, long id) implements Serializable {

    /**
     * @return like {@code user:42}, what the sessions of an account are found by
     */
    public String name() {
        return this.kind.name().toLowerCase(Locale.ROOT) + ":" + this.id;
    }

}
