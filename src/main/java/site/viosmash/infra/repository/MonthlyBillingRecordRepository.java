package site.viosmash.infra.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import site.viosmash.infra.entity.MonthlyBillingRecord;

import java.time.LocalDateTime;

@Repository
public interface MonthlyBillingRecordRepository extends JpaRepository<MonthlyBillingRecord, String> {
    boolean existsByUserIdAndBillingMonth(String userId, LocalDateTime billingMonth);
}
