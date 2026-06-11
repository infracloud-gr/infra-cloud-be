package site.viosmash.infra.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import site.viosmash.infra.entity.Metric;

public interface MetricRepository extends JpaRepository<Metric, MetricRepository> {
}
