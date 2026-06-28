package site.viosmash.infra.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import site.viosmash.infra.dto.response.PortResponse;
import site.viosmash.infra.entity.Port;

import java.util.List;
import java.util.Optional;

public interface PortRepository extends JpaRepository<Port, String> {

    @Query("""
        SELECT new site.viosmash.infra.dto.response.PortResponse(
            p.id, p.iface, n.id, n.name, p.macAddress, p.ip, s.vlanId, s.gatewayIp,
            s.id, s.dnsNameServers, CONCAT('libvirt-', n.code),
            p.portType, s.cidr, s.name, CONCAT('ovs-', n.code), p.status
        )
        FROM Port p
        JOIN Subnet s ON p.subnetId = s.id
        JOIN Network n ON s.networkId = n.id
        WHERE (:deviceType IS NULL OR (p.deviceId = :deviceId AND p.deviceType = :deviceType))
            AND (:portType IS NULL OR p.portType = :portType)
    """)
    List<PortResponse> findAllByKeyword(String deviceId, Integer deviceType, Integer portType);

    @Query("""
        SELECT p
        FROM Port p
        WHERE (:iface IS NULL OR p.iface = :iface)
            AND (:macAddress IS NULL OR p.macAddress = :macAddress)
            AND (:ip IS NULL OR p.ip = :ip)
            AND (:subnetId IS NULL OR p.subnetId = :subnetId)
            AND (:deviceType IS NULL OR (p.deviceType = :deviceType AND p.deviceId = :deviceId))
            AND (:portType IS NULL OR p.portType = :portType)
            AND (:id IS NULL OR p.id = :id)
            AND (:status IS NULL OR p.status = :status)
    """)
    Optional<Port> findOneByKeyword(String iface, String macAddress, String ip, String subnetId, Integer deviceType, String deviceId, Integer portType, String id, Integer status);

    @Modifying
    void deleteAllByDeviceIdAndDeviceType(String vmId, int value);
}