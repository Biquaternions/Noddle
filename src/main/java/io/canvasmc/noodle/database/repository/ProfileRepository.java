package io.canvasmc.noodle.database.repository;

import io.canvasmc.noodle.database.entity.ProfileEntity;
import jakarta.persistence.LockModeType;
import java.net.InetAddress;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.NullMarked;
import org.springframework.data.domain.KeysetScrollPosition;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Window;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

@NullMarked
public interface ProfileRepository extends JpaRepository<ProfileEntity, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<ProfileEntity> findForUpdateById(Long id);

    List<ProfileEntity> findByExpiresAtLessThanEqualOrderByExpiresAt(Instant now, Limit limit);

    Optional<ProfileEntity> findByIdAndUserId(Long id, Long userId);

    List<ProfileEntity> findByUserId(Long userId, Limit limit);

    Window<ProfileEntity> findByUserIdAndExpiresAtAfterOrderByIdDesc(
            Long userId, Instant now, KeysetScrollPosition position, Limit limit);

    Window<ProfileEntity> findAllByOrderByIdDesc(KeysetScrollPosition position, Limit limit);

    Window<ProfileEntity> findByUserIdOrderByIdDesc(Long userId, KeysetScrollPosition position, Limit limit);

    Window<ProfileEntity> findByUploaderIpOrderByIdDesc(
            InetAddress uploaderIp, KeysetScrollPosition position, Limit limit);

}
