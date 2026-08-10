package site.viosmash.infra.schedule;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import site.viosmash.infra.agent.NetworkAgentService;
import site.viosmash.infra.agent.Node;
import site.viosmash.infra.entity.FirewallApplyRule;
import site.viosmash.infra.entity.Network;
import site.viosmash.infra.entity.Server;
import site.viosmash.infra.repository.NetworkRepository;
import site.viosmash.infra.repository.ServerRepository;
import site.viosmash.infra.service.FirewallApplyRuleService;
import site.viosmash.infra.service.SshService;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.Constant;
import site.viosmash.infra.util.enums.ServerType;
import site.viosmash.infra.util.enums.Status;

import java.util.List;


/**
 * @author Nguyen Quang Phu
 * @since 14/12/2025
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NetworkScheduleJob {

    private final ServerRepository serverRepository;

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
        List<Network> networks = networkRepository.findAll();
        List<Server> servers = serverRepository.findAllByKeyword(
                ServerType.COMPUTE.getValue(),
                null,
                Status.ACTIVE.getValue()
        );

        for (Network network : networks) {
            for (Server source : servers) {

                StringBuilder commands = new StringBuilder();

                for (int k = 0; k < servers.size(); k++) {
                    Server target = servers.get(k);

                    if (source.getId().equals(target.getId())) {
                        continue;
                    }

                    String vxlanIf = "vxlan-" + network.getVxlanId() + "-" + k;

                    commands.append(buildVxlanCommand(
                            vxlanIf,
                            network.getOvsName(),
                            target.getIp(),
                            network.getVxlanId()
                    ));
                }

                if (!commands.isEmpty()) {
                    sshService.executeCommand(
                            util.copy(source, Node.class),
                            commands.toString()
                    );
                }
            }
        }

        List<Server> routers = serverRepository.findAllByKeyword(
                ServerType.ROUTER.getValue(),
                null,
                Status.ACTIVE.getValue()
        );

        for (Server router : routers) {

            StringBuilder routerCommands = new StringBuilder();

            for (int k = 0; k < servers.size(); k++) {
                Server target = servers.get(k);

                String vxlanIf = "vxlan-" + Constant.NAT_OVS_VXLAN + "-" + k;

                routerCommands.append(buildVxlanCommand(
                        vxlanIf,
                        Constant.NAT_OVS_NETWORK,
                        target.getIp(),
                        Constant.NAT_OVS_VXLAN
                ));

                String computeCommand = buildVxlanCommand(
                        vxlanIf,
                        Constant.NAT_OVS_NETWORK,
                        router.getIp(),
                        Constant.NAT_OVS_VXLAN
                );

                sshService.executeCommand(
                        util.copy(target, Node.class),
                        computeCommand
                );
            }

            if (!routerCommands.isEmpty()) {
                sshService.executeCommand(
                        util.copy(router, Node.class),
                        routerCommands.toString()
                );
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

    private String buildVxlanCommand(String vxlanIf, String ovsBridge, String remoteIp, int vxlanId) {
        return String.format("""
                        VXLAN_IF="%1$s"
                        OVS_BRIDGE="%2$s"
                        REMOTE_IP="%3$s"
                        VXLAN_ID="%4$d"
                        
                        if ovs-vsctl --if-exists get Interface "$VXLAN_IF" name >/dev/null 2>&1; then
                        
                            CURRENT_REMOTE_IP=$(ovs-vsctl get Interface "$VXLAN_IF" options:remote_ip 2>/dev/null | tr -d '"')
                            ADMIN_STATE=$(ovs-vsctl get Interface "$VXLAN_IF" admin_state 2>/dev/null | tr -d '"')
                            LINK_STATE=$(ovs-vsctl get Interface "$VXLAN_IF" link_state 2>/dev/null | tr -d '"')
                        
                            if [ "$CURRENT_REMOTE_IP" = "$REMOTE_IP" ] &&
                               [ "$ADMIN_STATE" = "up" ] &&
                               [ "$LINK_STATE" = "up" ]; then
                        
                                echo "VXLAN $VXLAN_IF -> $REMOTE_IP is healthy, skipping"
                        
                            else
                        
                                echo "VXLAN $VXLAN_IF is unhealthy or misconfigured"
                                echo "  expected remote_ip: $REMOTE_IP"
                                echo "  actual remote_ip:   $CURRENT_REMOTE_IP"
                                echo "  admin_state:        $ADMIN_STATE"
                                echo "  link_state:         $LINK_STATE"
                                echo "Recreating VXLAN interface"
                        
                                ovs-vsctl --if-exists del-port "$OVS_BRIDGE" "$VXLAN_IF"
                        
                                ovs-vsctl add-port "$OVS_BRIDGE" "$VXLAN_IF" \\
                                    -- set interface "$VXLAN_IF" type=vxlan \\
                                    options:remote_ip="$REMOTE_IP" \\
                                    options:key="$VXLAN_ID" \\
                                    options:dst_port=4789
                            fi
                        
                        else
                        
                            echo "VXLAN $VXLAN_IF -> $REMOTE_IP does not exist, creating"
                        
                            ovs-vsctl add-port "$OVS_BRIDGE" "$VXLAN_IF" \\
                                -- set interface "$VXLAN_IF" type=vxlan \\
                                options:remote_ip="$REMOTE_IP" \\
                                options:key="$VXLAN_ID" \\
                                options:dst_port=4789
                        fi
                        
                        """,
                vxlanIf,
                ovsBridge,
                remoteIp,
                vxlanId
        );
    }
}