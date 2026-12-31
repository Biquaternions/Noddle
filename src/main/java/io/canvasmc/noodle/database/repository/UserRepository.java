package io.canvasmc.noodle.database.repository;

import io.canvasmc.noodle.database.entity.UserEntity;
import org.jspecify.annotations.NullMarked;
import org.springframework.data.jpa.repository.JpaRepository;

@NullMarked
public interface UserRepository extends JpaRepository<UserEntity, Long> {
}
