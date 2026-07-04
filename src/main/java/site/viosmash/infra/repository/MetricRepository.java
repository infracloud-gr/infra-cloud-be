package site.viosmash.infra.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import site.viosmash.infra.entity.Metric;

import java.util.List;

public interface MetricRepository extends JpaRepository<Metric, MetricRepository> {

    @Query("""
        SELECT m
        FROM Metric m
        WHERE m.machineType = :machineType
            AND m.machineId = :machineId
        ORDER BY m.collectedAt DESC
    """)
    List<Metric> findAllByKeyword(Pageable pageable, Integer machineType, String machineId);
}
