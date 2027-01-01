package io.canvasmc.noodle.database.repository;

import io.canvasmc.noodle.database.entity.UserEntity;
import io.canvasmc.noodle.database.entity.UserStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.NullMarked;
import org.springframework.data.domain.KeysetScrollPosition;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Window;
import org.springframework.data.jpa.repository.JpaRepository;

@NullMarked
public interface UserRepository extends JpaRepository<UserEntity, Long> {

    Optional<UserEntity> findByGithubId(long githubId);

    List<UserEntity> findByStatusAndStatusChangedAtLessThanEqual(UserStatus status, Instant before, Limit limit);

    long countByStatus(UserStatus status);

    Window<UserEntity> findAllByOrderByIdDesc(KeysetScrollPosition position, Limit limit);

    Window<UserEntity> findByStatusOrderByIdDesc(UserStatus status, KeysetScrollPosition position, Limit limit);

    Window<UserEntity> findByLoginContainingIgnoreCaseOrderByIdDesc(
            String login, KeysetScrollPosition position, Limit limit);

    Window<UserEntity> findByStatusAndLoginContainingIgnoreCaseOrderByIdDesc(
            UserStatus status, String login, KeysetScrollPosition position, Limit limit);

}
