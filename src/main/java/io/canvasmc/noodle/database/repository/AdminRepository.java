package io.canvasmc.noodle.database.repository;

import io.canvasmc.noodle.database.entity.AdminEntity;
import org.jspecify.annotations.NullMarked;
import org.springframework.data.jpa.repository.JpaRepository;

@NullMarked
public interface AdminRepository extends JpaRepository<AdminEntity, Long> {
}
