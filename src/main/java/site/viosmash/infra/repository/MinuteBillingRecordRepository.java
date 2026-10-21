package site.viosmash.infra.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import site.viosmash.infra.entity.MinuteBillingRecord;

import java.time.LocalDateTime;

@Repository
public interface MinuteBillingRecordRepository extends JpaRepository<MinuteBillingRecord, String> {
    boolean existsByUserIdAndBillingMinute(String userId, LocalDateTime billingMinute);
}
