package io.canvasmc.noodle.database.entity;

import io.canvasmc.noodle.security.authorization.Permission;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Someone who can log in to the admin panel.
 */
@Entity
@Table(
        name = "noodle_admins",
        uniqueConstraints = @UniqueConstraint(name = "noodle_admins_username_key", columnNames = "username")
)
@Getter
@Setter
@NoArgsConstructor
@NullMarked
public class AdminEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private @Nullable Long id;

    @Column(nullable = false, length = 64)
    private String username;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    // the root admin has every permission and can't be disabled or deleted
    @Setter(AccessLevel.NONE)
    @Column(nullable = false)
    private boolean root;

    @Column(nullable = false)
    private boolean enabled;

    // null for the root admin, and once the creating admin is deleted
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", foreignKey = @ForeignKey(name = "noodle_admins_created_by_fkey"))
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private @Nullable AdminEntity createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "last_login_at")
    private @Nullable Instant lastLoginAt;

    // not consulted for the root admin
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(
            name = "noodle_admin_permissions",
            joinColumns = @JoinColumn(
                    name = "admin_id",
                    foreignKey = @ForeignKey(name = "noodle_admin_permissions_admin_id_fkey")
            )
    )
    @OnDelete(action = OnDeleteAction.CASCADE)
    @Enumerated(EnumType.STRING)
    @Column(name = "permission", nullable = false, length = 32)
    private Set<Permission> permissions = new HashSet<>();

    public static AdminEntity newRoot() {
        final AdminEntity admin = new AdminEntity();
        admin.root = true;
        return admin;
    }

}
