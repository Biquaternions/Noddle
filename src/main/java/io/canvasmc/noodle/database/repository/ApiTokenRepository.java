package io.canvasmc.noodle.database.repository;

import io.canvasmc.noodle.database.entity.ApiTokenEntity;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.NullMarked;
import org.springframework.data.jpa.repository.JpaRepository;

@NullMarked
public interface ApiTokenRepository extends JpaRepository<ApiTokenEntity, Long> {

    Optional<ApiTokenEntity> findByTokenHash(String tokenHash);

    Optional<ApiTokenEntity> findByIdAndUserId(Long id, Long userId);

    List<ApiTokenEntity> findByUserIdOrderByIdAsc(Long userId);

    long countByUserId(Long userId);

}
