package site.viosmash.infra.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.viosmash.infra.repository.FirewallRepository;
import site.viosmash.infra.repository.FirewallRuleRepository;

@Service
@RequiredArgsConstructor
public class FirewallService {

    private final FirewallRepository firewallRepository;

    private final FirewallRuleRepository firewallRuleRepository;

    public Firewall create(FirewallCreateReqVO req) {
        Firewall firewall = ObjectUtils.copy(req, Firewall.class);
        firewallRepository.save(firewall);

        return firewall;
    }

    public Firewall update(String id, FirewallUpdateReqVO req) {
        Firewall firewall = this.firewallRepository.findById(id)
                .orElseThrow(() -> exception(404, "not found firewall"));

        if(!ObjectUtils.isNull(req.getDescription())
                && !req.getDescription().isEmpty()) {
            firewall.setDescription(req.getDescription());
        }

        if(!ObjectUtils.isNull(req.getName())
                && !req.getName().isEmpty()) {
            firewall.setName(req.getName());
        }

        this.firewallRepository.save(firewall);

        return firewall;
    }

    @Transactional
    public void deleteById(String firewallId) {
        this.firewallRepository.deleteById(firewallId);
        this.firewallRuleRepository.deleteAllByFirewallId(firewallId);
    }

    public Page<FirewallRespVO> getList(Pageable pageable, String keyword, Integer isApply) {
        String userId = null;
        if(keyword != null) {
            keyword = "%" + keyword.toLowerCase() + "%";
        } else {
            keyword = "%%";
        }

        return firewallRepository.findAllByKeyword(pageable, keyword, userId, isApply);
    }

    public FirewallRespVO getById(String firewallId) {
        return this.firewallRepository.findOneById(firewallId);
    }

    public Firewall copyFromDefault() {
        Firewall firewall = this.firewallRepository.findByIsDefault(true);
        if(firewall == null) return null;

        List<FirewallRule> firewallRules = firewallRuleRepository.findAllByFirewallId(firewall.getId());
        Firewall copyFirewall = new Firewall();
        copyFirewall.setDefault(false);
        copyFirewall.setName(firewall.getName());
        copyFirewall.setDescription(firewall.getDescription());

        List<FirewallRule> copyRules = firewallRules.stream()
                .map(r -> {
                    FirewallRule rule = new FirewallRule();
                    rule.setFirewallId(copyFirewall.getId());
                    rule.setType(r.getType());
                    rule.setProtocol(r.getProtocol());
                    rule.setPortRange(r.getPortRange());
                    return rule;
                })
                .toList();
        this.firewallRepository.save(copyFirewall);
        this.firewallRuleRepository.saveAll(copyRules);
        return firewall;
    }

}