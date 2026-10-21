package site.viosmash.infra.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.viosmash.infra.dto.request.FirewallCreateRequest;
import site.viosmash.infra.dto.request.FirewallUpdateRequest;
import site.viosmash.infra.dto.response.FirewallResponse;
import site.viosmash.infra.entity.Firewall;
import site.viosmash.infra.entity.FirewallRule;
import site.viosmash.infra.entity.User;
import site.viosmash.infra.repository.FirewallRepository;
import site.viosmash.infra.repository.FirewallRuleRepository;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.RoleType;
import site.viosmash.infra.util.enums.Status;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class FirewallService {

    private final FirewallRepository firewallRepository;

    private final FirewallRuleRepository firewallRuleRepository;

    private final Util util;

    public Firewall create(FirewallCreateRequest req) {
        Firewall firewall = util.copy(req, Firewall.class);
        firewallRepository.save(firewall);
        return firewall;
    }

    public Firewall update(String id, FirewallUpdateRequest req) {
        Firewall firewall = this.firewallRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("not found firewall"));

        if (req.getDescription() != null && !req.getDescription().isEmpty()) {
            firewall.setDescription(req.getDescription());
        }

        if (req.getName() != null && !req.getName().isEmpty()) {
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

    public Page<FirewallResponse> getList(Pageable pageable, String keyword, Integer isApply) {
        String userId = null;
        if (keyword != null) {
            keyword = "%" + keyword.toLowerCase() + "%";
        } else {
            keyword = "%%";
        }

        User user = util.getUser();
        if (user.getRoleType().equals(RoleType.USER.getValue())) {
            userId = user.getId();
        }

        return firewallRepository.findAllByKeyword(pageable, keyword, userId, isApply);
    }

    public FirewallResponse getById(String firewallId) {
        return this.firewallRepository.findOneById(firewallId);
    }

    @Transactional
    public void copy(String userId) {
        List<Firewall> firewalls = this.firewallRepository.findAllByStatus(Status.LOCKED.getValue());

        for (Firewall firewall : firewalls) {
            Firewall copyFirewall = new Firewall();
            copyFirewall.setDescription(firewall.getDescription());
            copyFirewall.setName(firewall.getName());
            copyFirewall.setCreatedUser(userId);
            firewallRepository.save(copyFirewall);

            List<FirewallRule> copyRules = firewallRuleRepository.findAllByFirewallId(firewall.getId())
                    .stream().map(rule -> {
                        FirewallRule copyRule = new FirewallRule()
                                .setFirewallId(copyFirewall.getId())
                                .setAction(rule.getAction())
                                .setPriority(rule.getPriority())
                                .setProtocol(rule.getProtocol())
                                .setDescription(rule.getDescription())
                                .setPortRange(rule.getPortRange())
                                .setSourceIp(rule.getSourceIp())
                                .setDestinationIp(rule.getDestinationIp());

                        return copyRule;
                    })
                    .toList();

            firewallRuleRepository.saveAll(copyRules);
        }
    }
}