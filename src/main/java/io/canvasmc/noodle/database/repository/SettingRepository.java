package io.canvasmc.noodle.database.repository;

import io.canvasmc.noodle.database.entity.SettingEntity;
import org.jspecify.annotations.NullMarked;
import org.springframework.data.jpa.repository.JpaRepository;

@NullMarked
public interface SettingRepository extends JpaRepository<SettingEntity, String> {
}
