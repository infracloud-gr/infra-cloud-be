package site.viosmash.infra.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import site.viosmash.infra.entity.HourlyBillingRecord;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface HourlyBillingRecordRepository extends JpaRepository<HourlyBillingRecord, String> {

    Optional<HourlyBillingRecord> findByUserIdAndBillingHour(String userId, LocalDateTime billingHour);

    boolean existsByUserIdAndBillingHour(String userId, LocalDateTime billingHour);

    Page<HourlyBillingRecord> findAllByUserIdOrderByBillingHourDesc(String userId, Pageable pageable);

    List<HourlyBillingRecord> findAllByUserIdAndBillingHourBetweenOrderByBillingHourDesc(
            String userId, LocalDateTime start, LocalDateTime end
    );
}
