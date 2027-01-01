package io.canvasmc.noodle.database.repository;

import io.canvasmc.noodle.database.entity.DailyStatEntity;
import io.canvasmc.noodle.database.entity.DailyStatId;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.springframework.data.jpa.repository.JpaRepository;

@NullMarked
public interface DailyStatRepository extends JpaRepository<DailyStatEntity, DailyStatId> {

    List<DailyStatEntity> findByIdMetricAndIdDayBetweenOrderByIdDayAsc(String metric, LocalDate from, LocalDate to);

}
