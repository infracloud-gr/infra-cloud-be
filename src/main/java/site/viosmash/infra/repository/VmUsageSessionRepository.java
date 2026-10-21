package site.viosmash.infra.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import site.viosmash.infra.entity.VmUsageSession;
import site.viosmash.infra.mq.listener.VmUpdateConfigListener;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface VmUsageSessionRepository extends JpaRepository<VmUsageSession, String> {

    @Query("""
        SELECT s FROM VmUsageSession s
        WHERE s.userId = :userId
          AND s.startedAt < :windowEnd
          AND (s.stoppedAt IS NULL OR s.stoppedAt > :windowStart)
          AND s.isLastCharge <> True
    """)
    List<VmUsageSession> findOverlappingSessions(
        @Param("userId") String userId,
        @Param("windowStart") LocalDateTime windowStart,
        @Param("windowEnd") LocalDateTime windowEnd
    );

    @Query("SELECT s FROM VmUsageSession s WHERE s.vmId = :vmId AND s.sessionStatus = 'RUNNING' AND s.isFinal <> True")
    Optional<VmUsageSession> findCurrentRunningSession(@Param("vmId") String vmId);

    Optional<VmUsageSession> findFirstByVmIdAndSessionStatusOrderByStartedAtDesc(String vmId, String sessionStatus);

    List<VmUsageSession> findAllByUserIdAndSessionStatus(String userId, String sessionStatus);

    List<VmUsageSession> findAllBySessionStatus(String sessionStatus);

    @Modifying
    @Query(value = """
        update
            set is_final = TRUE
        from vm_usage_session
        WHERE vm_id = :vmId and is_final = FALSE
    """, nativeQuery = true)
    int updateVmUsageSessionStatus(String vmId);
}
