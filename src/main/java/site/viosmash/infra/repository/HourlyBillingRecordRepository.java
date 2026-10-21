package site.viosmash.infra.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import site.viosmash.infra.entity.HourlyBillingRecord;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface HourlyBillingRecordRepository extends JpaRepository<HourlyBillingRecord, String> {

    Optional<HourlyBillingRecord> findByUserIdAndBillingHour(String userId, LocalDateTime billingHour);

    boolean existsByUserIdAndBillingHour(String userId, LocalDateTime billingHour);

    @Query("SELECT r FROM HourlyBillingRecord r WHERE r.userId = :userId " +
           "AND (:status IS NULL OR :status = '' OR r.billingStatus = :status) " +
           "ORDER BY r.billingHour DESC")
    Page<HourlyBillingRecord> searchRecords(String userId, String status, Pageable pageable);

    Page<HourlyBillingRecord> findAllByUserIdOrderByBillingHourDesc(String userId, Pageable pageable);

    List<HourlyBillingRecord> findAllByUserIdAndBillingHourBetweenOrderByBillingHourDesc(
            String userId, LocalDateTime start, LocalDateTime end
    );
}
