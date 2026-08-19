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
import site.viosmash.infra.util.aspect.log.LogActivity;
import site.viosmash.infra.util.enums.Action;
import site.viosmash.infra.util.enums.Module;

@Service
@RequiredArgsConstructor
public class FirewallRuleService {

    private final FirewallRuleRepository firewallRuleRepository;

    private final Util util;

    @LogActivity(action = Action.CREATE, module = Module.FIREWALL, description = "Tạo luật tường lửa mới")
    public FirewallRule create(FirewallRuleCreateRequest req) {
        FirewallRule rules = util.copy(req, FirewallRule.class);
        this.firewallRuleRepository.save(rules);
        return rules;
    }

    @LogActivity(action = Action.UPDATE, module = Module.FIREWALL, description = "Cập nhật luật tường lửa #{#id}")
    public FirewallRule update(String id, FirewallRuleUpdateRequest req) {
        FirewallRule firewallRule = this.firewallRuleRepository
                .findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Not found firewall rule with id: " + id));

        if (req.getProtocol() != null) firewallRule.setProtocol(req.getProtocol());

        if (req.getPortRange() != null && !req.getPortRange().isEmpty()) firewallRule.setPortRange(req.getPortRange());

        if (req.getSourceIp() != null && !req.getSourceIp().isEmpty()) firewallRule.setSourceIp(req.getSourceIp());

        if (req.getDestinationIp() != null && !req.getDestinationIp().isEmpty()) firewallRule.setDestinationIp(req.getDestinationIp());

        if (req.getPriority() != null) firewallRule.setPriority(req.getPriority());

        if (req.getDescription() != null && !req.getDescription().isEmpty()) firewallRule.setDescription(req.getDescription());

        if (req.getAction() != null && !req.getAction().isEmpty()) firewallRule.setAction(req.getAction());

        return firewallRuleRepository.save(firewallRule);
    }

    @LogActivity(action = Action.DELETE, module = Module.FIREWALL, description = "Xóa luật tường lửa #{#firewallRulesId}")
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