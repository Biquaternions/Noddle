package io.canvasmc.noodle.database.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * An account, which is a GitHub account that has logged in at least once.
 */
@Entity
@Table(
        name = "noodle_users",
        uniqueConstraints = @UniqueConstraint(name = "noodle_users_github_id_key", columnNames = "github_id"),
        // the job that deletes accounts whose deactivation period has passed
        indexes = @Index(name = "noodle_users_status_idx", columnList = "status, status_changed_at")
)
@Getter
@Setter
@NoArgsConstructor
@NullMarked
public class UserEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private @Nullable Long id;

    // GitHub's numeric id, which stays the same when the login is renamed
    @Column(name = "github_id", nullable = false)
    private long githubId;

    @Column(nullable = false, length = 64)
    private String login;

    @Column(name = "avatar_url")
    private @Nullable String avatarUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private UserStatus status;

    @Column(name = "status_changed_at", nullable = false)
    private Instant statusChangedAt;

    // why the account was banned
    @Column(name = "status_reason")
    private @Nullable String statusReason;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "banned_by", foreignKey = @ForeignKey(name = "noodle_users_banned_by_fkey"))
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private @Nullable AdminEntity bannedBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "last_login_at", nullable = false)
    private Instant lastLoginAt;

}
