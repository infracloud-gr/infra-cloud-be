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
import site.viosmash.infra.repository.FirewallRepository;
import site.viosmash.infra.repository.FirewallRuleRepository;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.Status;

import java.util.ArrayList;
import java.util.List;

import site.viosmash.infra.util.aspect.log.LogActivity;
import site.viosmash.infra.util.enums.Action;
import site.viosmash.infra.util.enums.Module;

@Service
@RequiredArgsConstructor
public class FirewallService {

    private final FirewallRepository firewallRepository;

    private final FirewallRuleRepository firewallRuleRepository;

    private final Util util;

    @LogActivity(action = Action.CREATE, module = Module.FIREWALL, description = "Tạo bức tường lửa #{#req.name}")
    public Firewall create(FirewallCreateRequest req) {
        Firewall firewall = util.copy(req, Firewall.class);
        firewallRepository.save(firewall);
        return firewall;
    }

    @LogActivity(action = Action.UPDATE, module = Module.FIREWALL, description = "Cập nhật bức tường lửa #{#req.name}")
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
    @LogActivity(action = Action.DELETE, module = Module.FIREWALL, description = "Xóa bức tường lửa #{#firewallId}")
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