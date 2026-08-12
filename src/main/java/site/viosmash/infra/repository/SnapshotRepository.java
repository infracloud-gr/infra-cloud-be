package site.viosmash.infra.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import site.viosmash.infra.dto.response.SnapshotResponse;
import site.viosmash.infra.entity.Snapshot;

public interface SnapshotRepository extends JpaRepository<Snapshot, String> {

    @Query("""
         SELECT new site.viosmash.infra.dto.response.SnapshotResponse(
            s.id, s.name, s.description, s.size, s.createdAt
         )
         FROM Snapshot s
         WHERE (LOWER(s.name) LIKE :keyword OR LOWER(s.description) LIKE :keyword)
            AND (:vmId IS NULL OR s.vmId = :vmId)
    """)
    Page<SnapshotResponse> findAllByKeyword(Pageable pageable, String userId, String keyword, String vmId);

    @Query("""
        SELECT COUNT(c.id)
        FROM Snapshot c
        WHERE c.vmId = :vmId
    """)
    int countByVmId(@Param("vmId") String vmId);

    @Query("""
        DELETE FROM Snapshot s WHERE s.vmId = :id
    """)
    @Modifying
    void deleteAllByVmId(@Param("id") String id);

    @Query(value = """
        SELECT s.id
        FROM snapshot s
        WHERE s.vm_id = :vmId
        ORDER BY s.created_at DESC
        LIMIT 1
    """, nativeQuery = true)
    String findLatestByVmId(String vmId);

    Object findByParentId(String parentId);
}