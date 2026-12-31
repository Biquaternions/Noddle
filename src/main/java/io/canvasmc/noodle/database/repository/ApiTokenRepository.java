package io.canvasmc.noodle.database.repository;

import io.canvasmc.noodle.database.entity.ApiTokenEntity;
import org.jspecify.annotations.NullMarked;
import org.springframework.data.jpa.repository.JpaRepository;

@NullMarked
public interface ApiTokenRepository extends JpaRepository<ApiTokenEntity, Long> {
}
