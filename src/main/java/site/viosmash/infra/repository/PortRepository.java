package site.viosmash.infra.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import site.viosmash.infra.dto.response.PortResponse;
import site.viosmash.infra.entity.Port;

import java.util.List;
import java.util.Optional;

public interface PortRepository extends JpaRepository<Port, String> {

    @Query("""
        SELECT new site.viosmash.infra.dto.response.PortResponse(
            p.id, p.iface, n.id, p.macAddress, p.ip, s.vlanId, s.gatewayIp,
            s.id, s.dnsNameServers, CONCAT('libvirt-', n.code),
            p.portType, s.cidr, s.name, CONCAT('ovs-', n.code)
        )
        FROM Port p
        JOIN Subnet s ON p.subnetId = s.id
        JOIN Network n ON s.networkId = n.id
        WHERE (:deviceType IS NULL OR (p.deviceId = :deviceId AND p.deviceType = :deviceType))
            AND (:portType IS NULL OR p.portType = :portType)
    """)
    List<PortResponse> findAllByKeyword(String deviceId, Integer deviceType, Integer portType);

    Optional<Port> findByIface(String iface);

    Optional<Port> findByMacAddress(String macAddress);

    Optional<Port> findAllByDeviceIdAndDeviceTypeAndSubnetId(String deviceId,
                                                             Integer deviceType,
                                                             String subnetId);

    Optional<Port> findByIpAndSubnetId(String ip, String subnetId);

    Optional<Port> findByIpAndDeviceTypeAndDeviceId(String ip, Integer deviceEnum, String id);

    @Modifying
    void deleteAllByDeviceIdAndDeviceType(String vmId, int value);
}