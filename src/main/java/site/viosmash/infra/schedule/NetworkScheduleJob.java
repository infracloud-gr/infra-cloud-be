package site.viosmash.infra.schedule;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import site.viosmash.infra.agent.NetworkAgentService;
import site.viosmash.infra.agent.Node;
import site.viosmash.infra.dto.response.PortResponse;
import site.viosmash.infra.dto.response.VirtualMachineResponse;
import site.viosmash.infra.entity.*;
import site.viosmash.infra.repository.*;
import site.viosmash.infra.service.FirewallApplyRuleService;
import site.viosmash.infra.service.SshService;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.*;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.UUID;


/**
 * @author Nguyen Quang Phu
 * @since 14/12/2025
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NetworkScheduleJob {

    private final ServerRepository serverRepository;

    private final RouterRepository routerRepository;

    private final SshService sshService;

    private final NetworkAgentService networkAgentService;

    private final NetworkRepository networkRepository;

    private final FirewallApplyRuleService firewallApplyRuleService;

    private final Util util;

    @Scheduled(fixedRateString = "${schedule.server.fixed-rate}")
    public void checkOvsNetwork() {
        List<Network> networks = this.networkRepository.findAll();
        for (Network network : networks) {
            List<Server> computeServers = serverRepository.findAllByKeyword(ServerType.COMPUTE.getValue(), null, Status.ACTIVE.getValue());

            for (Server compute : computeServers) {
                Node node = util.copy(compute, Node.class);
                networkAgentService.createNetwork(node, network);
            }
        }
    }

    @Scheduled(fixedRateString = "${schedule.server.fixed-rate}")
    public void autoMountVxlan() {
        List<Network> networks = this.networkRepository.findAll();
        List<Server> servers = serverRepository.findAllByKeyword(ServerType.COMPUTE.getValue(), null, Status.ACTIVE.getValue());

        for (int i = 0; i < networks.size(); i++) {
            Network network = networks.get(i);

            for (int j = 0; j < servers.size(); j++) {
                Server source = servers.get(j);

                StringBuilder commands = new StringBuilder();

                for (int k = 0; k < servers.size(); k++) {
                    Server target = servers.get(k);

                    if (source.getId().equals(target.getId()))
                        continue;

                    String vxLanInf = "vxlan-" + network.getVxlanId() + "-" + k;

                    commands.append(String.format("""
                                    ovs-vsctl --if-exists del-port %s %s
                                    ovs-vsctl add-port %s %s \
                                    -- set interface %s type=vxlan \
                                    options:remote_ip=%s \
                                    options:key=%d \
                                    options:dst_port=4789;
                                    """,
                            network.getOvsName(), vxLanInf,
                            network.getOvsName(),
                            vxLanInf,
                            vxLanInf,
                            target.getIp(),
                            network.getVxlanId()
                    ));
                }

                if (commands.length() > 0) {
                    sshService.executeCommand(util.copy(source, Node.class), commands.toString());
                }
            }
        }
    }

    @Scheduled(fixedRateString = "${schedule.server.refresh-firewall.fixed-rate}", initialDelay = 30_000)
    public void refreshFirewall() {
        List<FirewallApplyRule> firewallApplyRules = firewallApplyRuleService.getFirewallApplyRulesRepository().findAll();

        for (FirewallApplyRule applyRule : firewallApplyRules) {
            try {
                firewallApplyRuleService.refresh(applyRule.getVmId(), applyRule.getFirewallId());
            } catch (Exception ex) {
                log.warn("[schedule][refresh-firewall]: {}", ex.getMessage());
                ex.printStackTrace();
            }
        }
    }
}