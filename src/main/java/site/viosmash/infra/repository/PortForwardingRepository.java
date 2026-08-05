package site.viosmash.infra.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import site.viosmash.infra.entity.PortForwarding;

import java.util.List;
import java.util.Optional;

public interface PortForwardingRepository extends JpaRepository<PortForwarding, String> {

    @Query("""
        SELECT p
        FROM PortForwarding p
        WHERE p.routerId = :routerId
            AND p.status = 1
    """)
    List<PortForwarding> findAllByRouterId(String routerId);

    @Query("""
        SELECT p
        FROM PortForwarding p
        WHERE (:computeServerId IS NULL OR p.computeServerId = :computeServerId)
            AND (:serverPort IS NULL OR p.serverPort = :serverPort)
            AND (:vmPort IS NULL OR p.vmPort = :vmPort)
            AND (:vmId IS NULL OR p.vmId = :vmId)
            AND (:prefixDomain IS NULL OR p.prefixDomain = :prefixDomain AND p.isHttp IS TRUE)
    """)
    Optional<PortForwarding> findOneByKeyword(String computeServerId, Integer serverPort, String vmId, Integer vmPort, String prefixDomain);

    @Query("""
        SELECT p
        FROM PortForwarding p
        WHERE p.vmId = :vmId
            AND p.status = 1
    """)
    Page<PortForwarding> findAllByKeyword(Pageable pageable, String vmId);

    @Modifying
    void deleteAllByVmId(String vmId);
}