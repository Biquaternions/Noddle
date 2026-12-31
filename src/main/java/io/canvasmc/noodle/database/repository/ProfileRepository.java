package io.canvasmc.noodle.database.repository;

import io.canvasmc.noodle.database.entity.ProfileEntity;
import org.jspecify.annotations.NullMarked;
import org.springframework.data.jpa.repository.JpaRepository;

@NullMarked
public interface ProfileRepository extends JpaRepository<ProfileEntity, Long> {
}
