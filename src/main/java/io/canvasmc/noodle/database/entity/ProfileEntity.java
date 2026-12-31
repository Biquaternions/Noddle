package io.canvasmc.noodle.database.entity;

import io.canvasmc.noodle.storage.StorageType;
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
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import java.net.InetAddress;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * What Noodle knows about an uploaded profile.
 */
@Entity
@Table(
        name = "noodle_profiles",
        indexes = {
                // a user's profiles, newest first
                @Index(name = "noodle_profiles_user_idx", columnList = "user_id, created_at"),
                // the expiry job
                @Index(name = "noodle_profiles_expires_at_idx", columnList = "expires_at"),
                // moderation: everything uploaded from an address
                @Index(name = "noodle_profiles_uploader_ip_idx", columnList = "uploader_ip")
        }
)
@Getter
@Setter
@NoArgsConstructor
@NullMarked
public class ProfileEntity {

    /**
     * The public key of a profile is derived from it, see {@link io.canvasmc.noodle.util.KeyCodec}.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "noodle_profile_id")
    @SequenceGenerator(name = "noodle_profile_id", sequenceName = "noodle_profile_id_seq")
    private @Nullable Long id;

    // null for an anonymous upload
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", foreignKey = @ForeignKey(name = "noodle_profiles_user_fkey"))
    private @Nullable UserEntity user;

    @JdbcTypeCode(SqlTypes.INET)
    @Column(name = "uploader_ip")
    private @Nullable InetAddress uploaderIp;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 8)
    private StorageType storage;

    @Column(name = "platform_name", nullable = false, length = 64)
    private String platformName;

    @Column(name = "platform_version", nullable = false, length = 64)
    private String platformVersion;

    @Column(name = "minecraft_version", nullable = false, length = 64)
    private String minecraftVersion;

    @Column(name = "profiler_version", nullable = false, length = 64)
    private String profilerVersion;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "duration_micros", nullable = false)
    private long durationMicros;

    // the number of the header's Mode
    @Column(nullable = false)
    private int mode;

    @Column(nullable = false)
    private long views;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "hard_expires_at", nullable = false)
    private Instant hardExpiresAt;

}
