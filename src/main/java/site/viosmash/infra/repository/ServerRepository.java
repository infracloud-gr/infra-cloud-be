package site.viosmash.infra.repository;

import org.jetbrains.annotations.NotNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import site.viosmash.infra.dto.response.ServerResponse;
import site.viosmash.infra.dto.response.StatisticCount;
import site.viosmash.infra.entity.Server;

import java.util.List;
import java.util.Optional;

public interface ServerRepository extends JpaRepository<Server, String> {

    @Query("""
        SELECT new site.viosmash.infra.dto.response.ServerResponse(
            cs.id, cs.ip, cs.privateIp, cs.name, cs.status, cs.macAddress,
            cs.sshPort, cs.privateDomain, cs.publicDomain, cs.type
        )
        FROM Server cs
        WHERE (LOWER(cs.name) LIKE :keyword OR cs.ip LIKE :keyword)
            AND (:status IS NULL OR cs.status = :status)
            AND (:type IS NULL OR cs.type = :type)
    """)
    Page<ServerResponse> findAllByKeyword(Pageable pageable, Integer type, String keyword, Integer status);

    @Query("""
        SELECT cs
        FROM Server cs
        WHERE (:keyword IS NULL OR (LOWER(cs.name) LIKE :keyword OR cs.ip LIKE :keyword))
            AND (:status IS NULL OR cs.status = :status)
            AND (:type IS NULL OR cs.type = :type)
        ORDER BY cs.cpuUsagePercent DESC, cs.ramUsagePercent DESC, cs.diskUsagePercent DESC
    """)
    List<Server> findAllByKeyword(Integer type, String keyword, Integer status);

    @Query("""
        SELECT cs
        FROM Server cs
        WHERE cs.id = :id
            AND (:status IS NULL OR cs.status = :status)
    """)
    Optional<Server> findById(String id, Integer status);

    @Query("""
        SELECT new site.viosmash.infra.dto.response.ServerResponse(
            cs.id, cs.ip, cs.privateIp, cs.name, cs.username, cs.password, cs.ram,
            cs.cpu, cs.rootDisk, cs.usedRam, cs.usedCpu, cs.usedDisk,
            cs.status, cs.sshPort, cs.macAddress, cs.privateDomain, cs.publicDomain
        )
        FROM Server cs
        WHERE cs.id = :id
            AND cs.status = :status
    """)
    Optional<ServerResponse> findOneByIdAndStatus(String id, Integer status);

    @Modifying
    @org.springframework.transaction.annotation.Transactional
    @Query("UPDATE Server s SET s.status = :status WHERE s.id = :id")
    int updateStatus(@Param("id") String id, @Param("status") Integer status);

    @Modifying
    @org.springframework.transaction.annotation.Transactional
    @Query("UPDATE Server s SET s.cpuUsagePercent = :cpu, s.ramUsagePercent = :ram, s.diskUsagePercent = :disk WHERE s.id = :id")
    int updateMetrics(@Param("id") String id, @Param("cpu") Double cpu, @Param("ram") Double ram, @Param("disk") Double disk);

    @Query(value = """
        SELECT
            SUM(CASE WHEN s.status = 1 THEN 1 ELSE 0 END),
            SUM(CASE WHEN s.status = 0 THEN 1 ELSE 0 END)
        FROM server s
    """, nativeQuery = true)
    StatisticCount countServer();

    @Query("SELECT COALESCE(SUM(s.cpu), 0), COALESCE(SUM(s.ram), 0.0) FROM Server s WHERE s.status = 1")
    java.util.List<Object[]> sumTotalResources();

    @Query("""
        SELECT s FROM Server s
        WHERE s.type = :type AND s.status = :status
          AND s.id != :excludeServerId
          AND s.cpuUsagePercent <= :maxCpuPercent
          AND s.ramUsagePercent <= :maxRamPercent
          AND s.diskUsagePercent <= :maxDiskPercent
          AND (s.cpu - s.usedCpu - s.holdingCpu) >= :requiredCpu
          AND (s.ram - s.usedRam - s.holdingRam) >= :requiredRam
          AND (s.rootDisk - s.usedDisk) >= :requiredDisk
        ORDER BY (s.ram - s.usedRam - s.holdingRam) DESC
    """)
    List<Server> findServersForMigration(
            @Param("type") Integer type,
            @Param("status") Integer status,
            @Param("excludeServerId") String excludeServerId,
            @Param("maxCpuPercent") Double maxCpuPercent,
            @Param("maxRamPercent") Double maxRamPercent,
            @Param("maxDiskPercent") Double maxDiskPercent,
            @Param("requiredCpu") Integer requiredCpu,
            @Param("requiredRam") Float requiredRam,
            @Param("requiredDisk") Float requiredDisk,
            Pageable pageable
    );

    @Modifying
    @Query("""
        UPDATE Server s
        SET
            s.holdingCpu = s.holdingCpu + :diffCpu,
            s.holdingRam = s.holdingRam + :diffRam,
            s.holdingDisk = s.holdingDisk + :diffDisk
        WHERE s.id = :serverId
          AND (s.cpu - s.usedCpu - s.holdingCpu) > :diffCpu
          AND (s.ram - s.usedRam - s.holdingRam) > :diffRam
          AND (s.rootDisk - s.usedDisk - s.holdingDisk) > :diffDisk
    """)
    int allocateHoldingResources(@Param("serverId") String serverId,
                                 @Param("diffCpu") Integer diffCpu,
                                 @Param("diffRam") Float diffRam,
                                 @Param("diffDisk") Float diffDisk);
    
    @Modifying
    @Query("""
        UPDATE Server s
        SET
            s.holdingCpu = s.holdingCpu - :diffCpu,
            s.holdingRam = s.holdingRam - :diffRam,
            s.holdingDisk = s.holdingDisk - :diffDisk
        WHERE s.id = :serverId
    """)
    int releaseHoldingResources(@Param("serverId") String serverId,
                                @Param("diffCpu") Integer diffCpu,
                                @Param("diffRam") Float diffRam,
                                @Param("diffDisk") Float diffDisk);

    @Modifying
    @Query("""
        UPDATE Server s
        SET s.holdingCpu = s.holdingCpu - :diffCpu,
            s.holdingRam = s.holdingRam - :diffRam,
            s.holdingDisk = s.holdingDisk - :diffDisk,
            s.usedCpu = s.usedCpu + :diffCpu,
            s.usedRam = s.usedRam + :diffRam,
            s.usedDisk = s.usedDisk + :diffDisk
        WHERE s.id = :serverId
    """)
    int commitHoldingResources(@Param("serverId") String serverId,
                               @Param("diffCpu") Integer diffCpu,
                               @Param("diffRam") Float diffRam,
                               @Param("diffDisk") Float diffDisk);

    @Modifying
    @Query("""
        UPDATE Server s
        SET s.usedCpu = s.usedCpu - :diffCpu,
            s.usedRam = s.usedRam - :diffRam,
            s.usedDisk = s.usedDisk - :diffDisk
        WHERE s.id = :serverId
    """)
    int releaseUsedResources(@Param("serverId") String serverId,
                             @Param("diffCpu") Integer diffCpu,
                             @Param("diffRam") Float diffRam,
                             @Param("diffDisk") Float diffDisk);

    @Modifying
    @Query("""
        UPDATE Server s
        SET s.usedCpu = s.usedCpu + :diffCpu,
            s.usedRam = s.usedRam + :diffRam,
            s.usedDisk = s.usedDisk + :diffDisk
        WHERE s.id = :serverId
    """)
    int commitUsedResources(@Param("serverId") String serverId,
                             @Param("diffCpu") Integer diffCpu,
                             @Param("diffRam") Float diffRam,
                             @Param("diffDisk") Float diffDisk);

    @Query("""
        SELECT s
        FROM Server s
        WHERE s.id = :id
            AND s.status IN (:status)        
    """)
    Server findByIdAndStatusIn(String id, List<Integer> status);
}