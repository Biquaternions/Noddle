package io.canvasmc.noodle.database.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * An address or network that may not use Noodle.
 */
@Entity
@Table(
        name = "noodle_ip_blocks",
        uniqueConstraints = @UniqueConstraint(name = "noodle_ip_blocks_network_key", columnNames = "network")
)
@Getter
@Setter
@NoArgsConstructor
@NullMarked
public class IpBlockEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private @Nullable Long id;

    // canonical CIDR text, a single address being a /32 or /128
    @Column(nullable = false, length = 49)
    private String network;

    @Column
    private @Nullable String reason;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", foreignKey = @ForeignKey(name = "noodle_ip_blocks_created_by_fkey"))
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private @Nullable AdminEntity createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    // null for a block without an end
    @Column(name = "expires_at")
    private @Nullable Instant expiresAt;

}
