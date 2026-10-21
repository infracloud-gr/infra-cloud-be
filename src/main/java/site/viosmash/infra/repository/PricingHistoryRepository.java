package site.viosmash.infra.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import site.viosmash.infra.entity.PricingHistory;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface PricingHistoryRepository extends JpaRepository<PricingHistory, String> {

    @Query("""
        SELECT p FROM PricingHistory p
        WHERE p.effectiveFrom <= :targetTime
          AND (p.effectiveTo IS NULL OR p.effectiveTo > :targetTime)
        ORDER BY p.effectiveFrom DESC
    """)
    List<PricingHistory> findPricingAtTime(@Param("targetTime") LocalDateTime targetTime);

    default Optional<PricingHistory> findCurrentPricing(LocalDateTime targetTime) {
        List<PricingHistory> list = findPricingAtTime(targetTime);
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }
}
