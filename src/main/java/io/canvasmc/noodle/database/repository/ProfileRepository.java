package io.canvasmc.noodle.database.repository;

import io.canvasmc.noodle.database.entity.ProfileEntity;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.NullMarked;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

@NullMarked
public interface ProfileRepository extends JpaRepository<ProfileEntity, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<ProfileEntity> findForUpdateById(Long id);

    List<ProfileEntity> findByExpiresAtLessThanEqualOrderByExpiresAt(Instant now, Limit limit);

    Optional<ProfileEntity> findByIdAndUserId(Long id, Long userId);

    List<ProfileEntity> findByUserId(Long userId, Limit limit);

    List<ProfileEntity> findByUserIdAndExpiresAtAfterOrderByIdDesc(Long userId, Instant now, Limit limit);

    List<ProfileEntity> findByUserIdAndIdLessThanAndExpiresAtAfterOrderByIdDesc(
            Long userId, Long before, Instant now, Limit limit);

}
