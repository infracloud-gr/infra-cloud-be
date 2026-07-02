package site.viosmash.infra.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import site.viosmash.infra.dto.response.FirewallApplyRuleResponse;
import site.viosmash.infra.entity.FirewallApplyRule;

import java.util.List;

public interface FirewallApplyRuleRepository extends JpaRepository<FirewallApplyRule, String> {

    @Query("""
        SELECT
            f.id, f.name, fa.deviceId, fa.deviceType
        FROM FirewallApplyRule fa
            JOIN Firewall f ON fa.firewallId = f.id
        WHERE fa.deviceId = :deviceId AND fa.deviceType = :device
    """)
    List<FirewallApplyRuleResponse> findByDevice(Integer device, String deviceId);

    boolean existsByFirewallIdAndDeviceIdAndDeviceType(String firewallId, String deviceId, Integer deviceType);

    List<FirewallApplyRule> findAllByDeviceIdAndDeviceType(String deviceId, Integer deviceType);

    List<FirewallApplyRule> findAllByFirewallId(String firewallId);

    @Modifying
    void deleteByDeviceIdAndFirewallId(String vmId, String firewallId);
}