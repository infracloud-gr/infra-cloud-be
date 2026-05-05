package site.viosmash.infra.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import site.viosmash.infra.dto.response.ServerResponse;
import site.viosmash.infra.entity.Server;

import java.util.List;

public interface ServerRepository extends JpaRepository<Server, String> {

    List<Server> findAllByTypeAndStatus(Integer type, Integer status);

    @Query("""
        SELECT new site.viosmash.infra.dto.response.ServerResponse(
            cs.id,
            cs.ip,
            cs.name,
            cs.status,
            cs.macAddress,
            cs.sshPort,
            cs.domain
        )
        FROM Server cs
        WHERE (LOWER(cs.name) LIKE :keyword OR cs.ip LIKE :keyword)
            AND (:status IS NULL OR cs.status = :status)
            AND (:type IS NULL OR cs.type = :type)
    """)
    Page<ServerResponse> findAllByKeyword(Pageable pageable, Integer type, String keyword, Integer status);


    @Query("""
        SELECT new site.viosmash.infra.dto.response.ServerResponse(
            cs.id,
            cs.ip,
            cs.name,
            cs.username,
            cs.password,
            cs.ram,
            cs.cpu,
            cs.rootDisk,
            cs.usedRam,
            cs.status,
            cs.sshPort,
            cs.macAddress,
            cs.domain
        )
        FROM Server cs
        WHERE cs.id = :id
    """)
    ServerResponse findOneById(String id);

    @Query("""
        SELECT c
        FROM Server c
        WHERE c.status = 1
            AND (c.cpu - c.usedCpu) >= :cpu
            AND (c.ram - c.usedRam) >= :ram
            AND c.type = 0
        ORDER BY (c.cpu - c.usedCpu + c.ram - c.usedRam) DESC
        LIMIT 1
    """)
    Server findBestComputeServer(@Param("cpu") int cpu, @Param("ram") float ram);
}