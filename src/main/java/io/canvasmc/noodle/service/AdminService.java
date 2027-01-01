package io.canvasmc.noodle.service;

import io.canvasmc.noodle.configuration.properties.AdminBootstrapProperties;
import io.canvasmc.noodle.database.entity.AdminEntity;
import io.canvasmc.noodle.database.repository.AdminRepository;
import io.canvasmc.noodle.exception.ApiException;
import io.canvasmc.noodle.exception.ErrorCode;
import io.canvasmc.noodle.ratelimit.RateLimiter;
import io.canvasmc.noodle.security.AccountSessions;
import io.canvasmc.noodle.security.authentication.AccountKind;
import io.canvasmc.noodle.security.authentication.AccountPrincipal;
import io.canvasmc.noodle.security.authorization.Permission;
import io.canvasmc.noodle.settings.NoodleSettings;
import io.canvasmc.noodle.util.AddressUtil;
import jakarta.annotation.PostConstruct;
import java.net.InetAddress;
import java.time.Clock;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Blocking;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@NullMarked
@RequiredArgsConstructor
public class AdminService {

    private static final Logger LOGGER = LoggerFactory.getLogger(AdminService.class);
    private static final String DUMMY_PASSWORD = "not-the-password-of-any-admin";

    private final AdminRepository admins;
    private final AdminBootstrapProperties bootstrap;
    private final PasswordEncoder passwords;
    private final AccountSessions sessions;
    private final RateLimiter limiter;
    private final TransactionTemplate transactions;
    private final Clock clock;

    private volatile @Nullable String dummyHash;

    @Blocking
    @PostConstruct
    public void createRoot() {
        if (this.admins.existsByRootTrue()) {
            return;
        }
        final String username = this.bootstrap.username();
        final String password = this.bootstrap.password();
        if (username.isBlank() || password.isBlank()) {
            LOGGER.warn("There is no root admin. Set NOODLE_ADMIN_USERNAME and NOODLE_ADMIN_PASSWORD to create one");
            return;
        }
        final AdminEntity root = AdminEntity.newRoot();
        root.setUsername(username);
        root.setPasswordHash(this.passwords.encode(password));
        root.setEnabled(true);
        root.setCreatedAt(this.clock.instant());
        this.admins.save(root);
        LOGGER.info("Created the root admin '{}'", username);
    }

    @Blocking
    public long login(final String username, final String password, final @Nullable InetAddress address)
            throws ApiException {
        final String target = username.strip().toLowerCase(Locale.ROOT);
        final String addressSubject = AddressUtil.subject(address);
        this.limiter.checkAvailable(NoodleSettings.RATE_LOGIN_TARGET, target);
        this.limiter.checkAvailable(NoodleSettings.RATE_LOGIN_ADDRESS, addressSubject);
        final Optional<AdminEntity> found = this.admins.findByUsername(username);
        final boolean accepted;
        if (found.isEmpty()) {
            // as slow as a known name, so the time doesn't tell which names exist
            this.passwords.matches(password, this.dummyHash());
            accepted = false;
        } else {
            accepted = this.passwords.matches(password, found.get().getPasswordHash()) && found.get().isEnabled();
        }
        if (!accepted) {
            this.limiter.record(NoodleSettings.RATE_LOGIN_TARGET, target);
            this.limiter.record(NoodleSettings.RATE_LOGIN_ADDRESS, addressSubject);
            throw invalidCredentials();
        }
        final AdminEntity admin = found.get();
        admin.setLastLoginAt(this.clock.instant());
        return Objects.requireNonNull(this.admins.save(admin).getId());
    }

    @Blocking
    public AdminEntity get(final long adminId) throws ApiException {
        return this.admins.findById(adminId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "No admin exists under this id"));
    }

    @Blocking
    public Optional<AdminEntity> findEnabled(final long adminId) {
        return this.admins.findById(adminId).filter(AdminEntity::isEnabled);
    }

    public Set<Permission> permissionsOf(final AdminEntity admin) {
        if (admin.isRoot()) {
            return EnumSet.allOf(Permission.class);
        }
        final Set<Permission> permissions = EnumSet.noneOf(Permission.class);
        permissions.addAll(admin.getPermissions());
        return permissions;
    }

    @Blocking
    public void changeOwnPassword(final long adminId, final String current, final String replacement)
            throws ApiException {
        final AdminEntity admin = this.get(adminId);
        if (!this.passwords.matches(current, admin.getPasswordHash())) {
            throw invalidCredentials();
        }
        final String hash = this.passwords.encode(replacement);
        this.transactions.executeWithoutResult(_ -> this.get(adminId).setPasswordHash(hash));
        this.sessions.endAll(new AccountPrincipal(AccountKind.ADMIN, adminId));
    }

    @Blocking
    public List<AdminEntity> list() {
        return this.admins.findAllByOrderByIdAsc();
    }

    @Blocking
    public AdminEntity create(final String username, final String password, final Set<Permission> permissions,
            final long byAdminId) throws ApiException {
        if (this.admins.findByUsername(username).isPresent()) {
            throw new ApiException(ErrorCode.USERNAME_TAKEN, "An admin with this username already exists");
        }
        final AdminEntity admin = new AdminEntity();
        admin.setUsername(username);
        admin.setPasswordHash(this.passwords.encode(password));
        admin.setEnabled(true);
        admin.setPermissions(new HashSet<>(permissions));
        admin.setCreatedBy(this.admins.getReferenceById(byAdminId));
        admin.setCreatedAt(this.clock.instant());
        return this.admins.save(admin);
    }

    /**
     * @param permissions null to keep them
     * @param enabled     null to keep it
     */
    @Blocking
    public AdminEntity update(final long adminId, final @Nullable Set<Permission> permissions,
            final @Nullable Boolean enabled) throws ApiException {
        final AdminEntity updated = Objects.requireNonNull(this.transactions.execute(_ -> {
            final AdminEntity admin = this.changeable(adminId);
            if (permissions != null) {
                admin.getPermissions().clear();
                admin.getPermissions().addAll(permissions);
            }
            if (enabled != null) {
                admin.setEnabled(enabled);
            }
            return admin;
        }));
        if (Boolean.FALSE.equals(enabled)) {
            this.sessions.endAll(new AccountPrincipal(AccountKind.ADMIN, adminId));
        }
        return updated;
    }

    @Blocking
    public void setPassword(final long adminId, final String password) throws ApiException {
        final String hash = this.passwords.encode(password);
        this.transactions.executeWithoutResult(_ -> this.changeable(adminId).setPasswordHash(hash));
        this.sessions.endAll(new AccountPrincipal(AccountKind.ADMIN, adminId));
    }

    @Blocking
    public void delete(final long adminId, final long byAdminId) throws ApiException {
        this.changeable(adminId);
        if (adminId == byAdminId) {
            throw new ApiException(ErrorCode.FORBIDDEN, "An admin can't delete their own account");
        }
        this.sessions.endAll(new AccountPrincipal(AccountKind.ADMIN, adminId));
        this.admins.deleteById(adminId);
    }

    private AdminEntity changeable(final long adminId) throws ApiException {
        final AdminEntity admin = this.get(adminId);
        if (admin.isRoot()) {
            throw new ApiException(ErrorCode.FORBIDDEN, "The root admin can't be changed");
        }
        return admin;
    }

    private String dummyHash() {
        final String known = this.dummyHash;
        if (known != null) {
            return known;
        }
        final String created = this.passwords.encode(DUMMY_PASSWORD);
        this.dummyHash = created;
        return created;
    }

    private static ApiException invalidCredentials() {
        return new ApiException(ErrorCode.INVALID_CREDENTIALS, "The username or password is wrong");
    }

}
