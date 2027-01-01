package io.canvasmc.noodle.database.repository;

import io.canvasmc.noodle.database.entity.IpBlockEntity;
import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.springframework.data.jpa.repository.JpaRepository;

@NullMarked
public interface IpBlockRepository extends JpaRepository<IpBlockEntity, Long> {

    List<IpBlockEntity> findAllByOrderByIdDesc();

}
