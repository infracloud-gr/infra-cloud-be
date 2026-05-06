package site.viosmash.infra.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import site.viosmash.infra.repository.FirewallRuleRepository;

@Service
@RequiredArgsConstructor
public class FirewallRuleService {

    private final FirewallRuleRepository firewallRuleRepository;

    public FirewallRule create(FirewallRuleCreateReqVO req) {
        FirewallRule rules = ObjectUtils.copy(req, FirewallRule.class);
        this.firewallRuleRepository.save(rules);
        return rules;
    }

    public FirewallRule update(String id, FirewallRulesUpdateReqVO req) {
        FirewallRule firewallRule = this.firewallRuleRepository.findById(id)
                .orElseThrow(() -> exception(404, "Not found firewallRules"));



        return firewallRuleRepository.save(firewallRule);
    }


    public void deleteById(String firewallRulesId) {
        this.firewallRuleRepository.deleteById(firewallRulesId);
    }

    public Page<FirewallRuleRespVO> getList(Pageable pageable, String firewallId, Integer protocol) {
        return this.firewallRuleRepository.findAllByFirewallId(pageable, firewallId, protocol);
    }

    public FirewallRuleRespVO getById(String id) {
        return this.firewallRuleRepository.findOneById(id);
    }
}