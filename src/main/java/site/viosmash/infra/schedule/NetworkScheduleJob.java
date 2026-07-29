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

    private final PortRepository portRepository;

    private final NetworkAgentService networkAgentService;

    private final NetworkRepository networkRepository;

    private final PortForwardingRepository portForwardingRepository;

    private final VirtualMachineRepository virtualMachineRepository;

    private final FirewallApplyRuleService firewallApplyRuleService;

    private final Util util;

    @Scheduled(fixedRateString = "${schedule.server.fixed-rate}")
    public void checkRouter() {
        List<Server> computeServers = serverRepository.findAllByKeyword(ServerType.COMPUTE.getValue(), null, Status.ACTIVE.getValue());
        if (CollectionUtils.isEmpty(computeServers)) return;

        List<Router> routers = routerRepository.findAll();
        if (CollectionUtils.isEmpty(routers)) return;

        for (Server server : computeServers) {
            Node node = util.copy(server, Node.class);
            for (Router router : routers) {
                String resultMessage = sshService.executeCommand(node, String.format("""
                            OUTPUT=$(ip netns add %s 2>&1)
                            printf "$OUTPUT"
                        """, router.getInstanceName()));
                if (resultMessage.isEmpty()) {
                    createRouterPort(router, node);
                    createPortForwarding(router);
                }
            }
        }
    }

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

    private void createPortForwarding(Router router) {
        List<PortForwarding> portForwardings = portForwardingRepository.findAll();
        for (PortForwarding forwarding : portForwardings) {
            String scriptPath = Constant.PORT_FORWARDING_SCRIPT;
            InputStream localScriptStream = NetworkScheduleJob.class
                    .getClassLoader()
                    .getResourceAsStream(scriptPath);

            VirtualMachineResponse vm = virtualMachineRepository.findOneById(forwarding.getVmId()).orElseThrow(() -> new IllegalArgumentException("not found vm with id: " + forwarding.getVmId()));
            Port port = portRepository.findById(forwarding.getRouterPortId()).orElseThrow(() -> new IllegalArgumentException("not found port with id: " + forwarding.getRouterPortId()));

            String parameters = String.format(
                    "%d %d %s %s %s",
                    forwarding.getServerPort(),
                    forwarding.getVmPort(),
                    router.getInstanceName(),
                    port.getIp(),
                    vm.getIp()
            );


            try {
                sshService.executeScript(
                        util.copy(vm.getComputeServer(), Node.class),
                        localScriptStream,
                        parameters,
                        UUID.randomUUID() + "-auto-port-forwarding.sh");
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }
    }

    private void createRouterPort(Router router, Node node) {
        List<PortResponse> ports = this.portRepository.findAllByKeyword(router.getId(), DeviceType.ROUTER.getValue(), null);
        for (PortResponse port : ports) {
            if (port.getPortType().equals(PortType.NORMAL.getValue())) {
                String prefixSubnet = port.getCidr().split("/")[1];
                networkAgentService.attachPortRouter(
                        node,
                        port.getIface(), port.getMacAddress(), "ovs-" + port.getIface(),
                        router.getInstanceName(),
                        String.format("%s/%s", port.getGateway(), prefixSubnet),
                        port.getVlanId(),
                        port.getNetworkOvsName()
                );
            } else {
                String scriptPath = Constant.NAT_SCRIPT;
                InputStream localScriptStream = NetworkScheduleJob.class
                        .getClassLoader()
                        .getResourceAsStream(scriptPath);
                String parameters = String.format(
                        "%s %s %s",
                        router.getInstanceName(),
                        node.getIp(),
                        port.getIp()
                );
                try {
                    sshService.executeScript(node, localScriptStream, parameters, "auto-port.sh");
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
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

                    commands.append(String.format("""
                                    if ovs-vsctl --if-exists get Interface %1$s name >/dev/null 2>&1; then
                                        STATE=$(ovs-vsctl get Interface %1$s admin_state 2>/dev/null | tr -d '"')
                                        if [ "$STATE" != "up" ]; then
                                            ovs-vsctl --if-exists del-port %2$s %1$s
                                            ovs-vsctl add-port %2$s %1$s \
                                                -- set interface %1$s type=vxlan \
                                                options:remote_ip=%3$s \
                                                options:key=%4$d \
                                                options:dst_port=4789
                                        fi
                                    else
                                        ovs-vsctl add-port %2$s %1$s \
                                            -- set interface %1$s type=vxlan \
                                            options:remote_ip=%3$s \
                                            options:key=%4$d \
                                            options:dst_port=4789
                                    fi
                                    
                                    """,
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

                routerCommands.append(String.format("""
                                if ovs-vsctl --if-exists get Interface %1$s name >/dev/null 2>&1; then
                                    STATE=$(ovs-vsctl get Interface %1$s admin_state 2>/dev/null | tr -d '"')
                                    if [ "$STATE" != "up" ]; then
                                        ovs-vsctl --if-exists del-port %2$s %1$s
                                        ovs-vsctl add-port %2$s %1$s \
                                            -- set interface %1$s type=vxlan \
                                            options:remote_ip=%3$s \
                                            options:key=%4$d \
                                            options:dst_port=4789
                                    fi
                                else
                                    ovs-vsctl add-port %2$s %1$s \
                                        -- set interface %1$s type=vxlan \
                                        options:remote_ip=%3$s \
                                        options:key=%4$d \
                                        options:dst_port=4789
                                fi
                                
                                """,
                        vxlanIf,
                        Constant.NAT_OVS_NETWORK,
                        target.getIp(),
                        Constant.NAT_OVS_VXLAN
                ));

                String computeCommand = String.format("""
                                if ovs-vsctl --if-exists get Interface %1$s name >/dev/null 2>&1; then
                                    STATE=$(ovs-vsctl get Interface %1$s admin_state 2>/dev/null | tr -d '"')
                                    if [ "$STATE" != "up" ]; then
                                        ovs-vsctl --if-exists del-port %2$s %1$s
                                        ovs-vsctl add-port %2$s %1$s \
                                            -- set interface %1$s type=vxlan \
                                            options:remote_ip=%3$s \
                                            options:key=%4$d \
                                            options:dst_port=4789
                                    fi
                                else
                                    ovs-vsctl add-port %2$s %1$s \
                                        -- set interface %1$s type=vxlan \
                                        options:remote_ip=%3$s \
                                        options:key=%4$d \
                                        options:dst_port=4789
                                fi
                                """,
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
}