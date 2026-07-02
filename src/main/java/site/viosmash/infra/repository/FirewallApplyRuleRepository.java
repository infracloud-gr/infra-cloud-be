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
            f.id, f.name, fa.vmId
        FROM FirewallApplyRule fa
            JOIN Firewall f ON fa.firewallId = f.id
        WHERE fa.vmId = :vmId
    """)
    List<FirewallApplyRuleResponse> findAllByVmId(String vmId);

    boolean existsByVmId(String vmId);

    @Modifying
    void deleteByVmIdAndFirewallId(String vmId, String firewallId);
}