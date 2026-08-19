package site.viosmash.infra.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import site.viosmash.infra.entity.AggregatedActivityStats;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface AggregatedActivityStatsRepository extends JpaRepository<AggregatedActivityStats, Long> {

    Optional<AggregatedActivityStats> findByLogDateAndModuleAndAction(LocalDate logDate, int module, int action);

    @Query(value = """
        SELECT 
            DATE_FORMAT(log_date, '%Y-%m-%d') as logDate, 
            action, 
            SUM(success_count) as actionCount 
        FROM aggregated_activity_stats 
        WHERE log_date >= :start AND log_date <= :end 
          AND action IN (1, 2, 3)
        GROUP BY log_date, action
        ORDER BY logDate ASC
    """, nativeQuery = true)
    List<Object[]> countDailyActionsInMonth(
        @Param("start") LocalDate start, 
        @Param("end") LocalDate end
    );
}
