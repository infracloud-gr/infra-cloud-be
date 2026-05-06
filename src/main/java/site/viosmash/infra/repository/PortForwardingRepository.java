package site.viosmash.infra.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import site.viosmash.infra.entity.PortForwarding;

import java.util.Optional;

public interface PortForwardingRepository extends JpaRepository<PortForwarding, String> {

    Optional<PortForwarding> findByComputeServerIdAndServerPort(String computeServerId, int serverPort);

    Page<PortForwarding> findAllByVmId(Pageable pageable, String vmId);

    @Modifying
    void deleteAllByVmId(String vmId);
}