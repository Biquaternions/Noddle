package io.canvasmc.noodle.database.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * The stored value of one setting. A setting without a row has its default, see
 * {@link io.canvasmc.noodle.settings.NoodleSettings}.
 */
@Entity
@Table(name = "noodle_settings")
@Getter
@Setter
@NoArgsConstructor
@NullMarked
public class SettingEntity {

    @Id
    @Column(length = 64)
    private String key;

    @Column(nullable = false, columnDefinition = "text")
    private String value;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "updated_by", foreignKey = @ForeignKey(name = "noodle_settings_updated_by_fkey"))
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private @Nullable AdminEntity updatedBy;

}
