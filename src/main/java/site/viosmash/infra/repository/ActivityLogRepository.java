package site.viosmash.infra.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import site.viosmash.infra.dto.response.ActivityLogResponse;
import site.viosmash.infra.entity.ActivityLog;

public interface ActivityLogRepository extends JpaRepository<ActivityLog, String> {

    @Query("""
        SELECT new site.viosmash.infra.dto.response.ActivityLogResponse(
            a.id, a.module, a.action, a.ipAddress, a.userAgent, a.description,
            a.errorMessage, a.deviceType, a.osName, a.browserName, u.fullName, a.createdAt
        )
        FROM ActivityLog a
            LEFT JOIN User u ON a.createdUser = u.id
        WHERE (LOWER(a.description) LIKE :keyword
                OR a.ipAddress LIKE :keyword
                OR a.osName LIKE :keyword
                OR a.browserName LIKE :keyword
                OR a.deviceType LIKE :keyword
                OR a.errorMessage LIKE :keyword)
            AND (:action IS NULL OR a.action = :action)
            AND (:module IS NULL OR a.module = :module)
            AND (:status IS NULL OR a.status = :status)
            AND (u.fullName IS NULL OR u.fullName LIKE :keyword)
        ORDER BY a.createdAt DESC
    """)
    Page<ActivityLogResponse> findAllByKeyword(Pageable pageable, String keyword, Integer action, Integer module, Integer status);

    @Query(value = """
        SELECT 
            DATE_FORMAT(created_at, '%Y-%m-%d') as logDate, 
            action, 
            COUNT(*) as actionCount 
        FROM activity_log 
        WHERE created_at >= :start AND created_at <= :end 
          AND action IN (1, 2, 3)
          AND status >= 0
        GROUP BY DATE_FORMAT(created_at, '%Y-%m-%d'), action
        ORDER BY logDate ASC
    """, nativeQuery = true)
    java.util.List<Object[]> countDailyActionsInMonth(
        @Param("start") java.time.LocalDateTime start, 
        @Param("end") java.time.LocalDateTime end
    );
}
