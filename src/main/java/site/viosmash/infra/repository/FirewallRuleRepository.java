package site.viosmash.infra.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import site.viosmash.infra.dto.response.FirewallRuleResponse;
import site.viosmash.infra.entity.FirewallRule;

import java.util.List;

public interface FirewallRuleRepository extends JpaRepository<FirewallRule, String> {

    @Query("""
       SELECT fr
       FROM FirewallRule fr
       WHERE fr.firewallId = :firewallId
       ORDER BY fr.priority DESC
    """)
    List<FirewallRule> findAllByFirewallId(String firewallId);

    @Query("""
         SELECT new site.viosmash.infra.dto.response.FirewallRuleResponse(
            fr.id, fr.firewallId, fr.protocol, fr.type, fr.portRange, fr.sourceIp, fr.destinationIp, fr.priority, fr.description, fr.action
         )
         FROM FirewallRule fr
         WHERE (:firewallId IS NULL OR fr.firewallId = :firewallId)
            AND (:protocol IS NULL OR fr.protocol = :protocol)
         ORDER BY fr.priority DESC
    """)
    Page<FirewallRuleResponse> findAllByKeyword(Pageable pageable, String firewallId, Integer protocol);

    @Query("""
         SELECT new site.viosmash.infra.dto.response.FirewallRuleResponse(
            fr.id, fr.firewallId, fr.protocol, fr.type, fr.portRange, fr.sourceIp, fr.destinationIp, fr.priority, fr.description, fr.action
         )
         FROM FirewallRule fr
         WHERE fr.id = :id
    """)
    FirewallRuleResponse findOneById(String id);

    @Modifying
    void deleteAllByFirewallId(String firewallId);
}