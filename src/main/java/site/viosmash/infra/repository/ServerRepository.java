package site.viosmash.infra.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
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
        WHERE (:keyword IS NULL OR (LOWER(cs.name) LIKE :keyword OR cs.ip LIKE :keyword))
            AND (:status IS NULL OR cs.status = :status)
            AND (:type IS NULL OR cs.type = :type)
            AND (:isCluster IS NULL OR cs.isCluster = :isCluster)
        ORDER BY cs.cpuUsagePercent DESC, cs.ramUsagePercent DESC, cs.diskUsagePercent DESC
    """)
    List<Server> findAllByKeyword(Integer type, String keyword, Integer status, Boolean isCluster);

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

    @Query("""
        SELECT c
        FROM Server c
        WHERE c.status = 1
            AND (c.cpu - c.usedCpu) >= :cpu
            AND (c.ram - c.usedRam) >= :ram
            AND (c.rootDisk - c.usedDisk) >= :disk
            AND c.type = 0
        ORDER BY (c.cpu - c.usedCpu + c.ram - c.usedRam + c.rootDisk - c.usedDisk) DESC
        LIMIT 1
    """)
    Server findBestComputeServer(@Param("cpu") int cpu, @Param("ram") float ram, float disk);

    @Query(value = """
        SELECT
            SUM(CASE WHEN s.status = 1 THEN 1 ELSE 0 END),
            SUM(CASE WHEN s.status = 0 THEN 1 ELSE 0 END)
        FROM server s
    """, nativeQuery = true)
    StatisticCount countServer();
}