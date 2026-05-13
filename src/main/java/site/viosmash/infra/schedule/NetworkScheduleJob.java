package site.viosmash.infra.schedule;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import site.viosmash.infra.agent.NetworkAgentService;
import site.viosmash.infra.agent.Node;
import site.viosmash.infra.dto.response.PortResponse;
import site.viosmash.infra.dto.response.VirtualMachineResponse;
import site.viosmash.infra.entity.*;
import site.viosmash.infra.repository.*;
import site.viosmash.infra.service.SshService;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.DeviceType;
import site.viosmash.infra.util.enums.PortType;
import site.viosmash.infra.util.enums.ServerType;
import site.viosmash.infra.util.enums.Status;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.UUID;


/**
 * @author Nguyen Quang Phu
 * @since 14/12/2025
 */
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

                String scriptPath = "scripts/ovs-libvirt.sh";
                InputStream scriptStream = NetworkScheduleJob.class
                        .getClassLoader()
                        .getResourceAsStream(scriptPath);

                if (scriptStream == null) {
                    throw new IllegalStateException("Cannot find script: " + scriptPath);
                }

                String params = String.format("%s %s",
                        network.getOvsName(),
                        network.getLibvirtNetworkName());

                try {
                    sshService.executeScript(node, scriptStream, params, "auto-check-ovs-network.sh");
                } catch (IOException e) {
                    throw new RuntimeException("Failed to execute remote script", e);
                }
            }
        }
    }

    private void createPortForwarding(Router router) {
        List<PortForwarding> portForwardings = portForwardingRepository.findAll();
        for (PortForwarding forwarding : portForwardings) {
            String scriptPath = "scripts/port-forwarding.sh";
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
                String scriptPath = "scripts/nat.sh";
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
                                    ovs-vsctl add-port %s %s \
                                    -- set interface %s type=vxlan \
                                    options:remote_ip=%s \
                                    options:key=%d \
                                    options:dst_port=4789;
                                    """,
                            network.getOvsName(),
                            vxLanInf,
                            vxLanInf,
                            target.getIp(),
                            network.getVxlanId()
                    ));
                }

                if (commands.length() > 0) {
                    sshService.executeCommand(
                            util.copy(source, Node.class),
                            commands.toString()
                    );
                }
            }
        }
    }
}