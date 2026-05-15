package site.viosmash.infra.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import site.viosmash.infra.dto.request.FirewallRuleCreateRequest;
import site.viosmash.infra.dto.request.FirewallRuleUpdateRequest;
import site.viosmash.infra.dto.request.FirewallUpdateRequest;
import site.viosmash.infra.dto.response.FirewallRuleResponse;
import site.viosmash.infra.entity.FirewallRule;
import site.viosmash.infra.repository.FirewallRuleRepository;
import site.viosmash.infra.util.Util;

@Service
@RequiredArgsConstructor
public class FirewallRuleService {

    private final FirewallRuleRepository firewallRuleRepository;

    private final Util util;

    public FirewallRule create(FirewallRuleCreateRequest req) {
        FirewallRule rules = util.copy(req, FirewallRule.class);
        this.firewallRuleRepository.save(rules);
        return rules;
    }

    public FirewallRule update(String id, FirewallRuleUpdateRequest req) {
        FirewallRule firewallRule = this.firewallRuleRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("Not found firewall rule with id: " + id));
        return firewallRuleRepository.save(firewallRule);
    }


    public void deleteById(String firewallRulesId) {
        this.firewallRuleRepository.deleteById(firewallRulesId);
    }

    public Page<FirewallRuleResponse> getList(Pageable pageable, String firewallId, Integer protocol) {
        if (firewallId != null && firewallId.isEmpty()) {
            firewallId = null;
        }
        return this.firewallRuleRepository.findAllByKeyword(pageable, firewallId, protocol);
    }

    public FirewallRuleResponse getById(String id) {
        return this.firewallRuleRepository.findOneById(id);
    }
}