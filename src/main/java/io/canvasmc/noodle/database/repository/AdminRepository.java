package io.canvasmc.noodle.database.repository;

import io.canvasmc.noodle.database.entity.AdminEntity;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.NullMarked;
import org.springframework.data.jpa.repository.JpaRepository;

@NullMarked
public interface AdminRepository extends JpaRepository<AdminEntity, Long> {

    Optional<AdminEntity> findByUsername(String username);

    boolean existsByRootTrue();

    List<AdminEntity> findAllByOrderByIdAsc();

}
