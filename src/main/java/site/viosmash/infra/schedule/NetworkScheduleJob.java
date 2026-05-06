package site.viosmash.infra.schedule;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import site.viosmash.cli.Node;
import site.viosmash.cli.SshService;
import site.viosmash.compute.api.computeServer.ComputeServerApi;
import site.viosmash.compute.api.computeServer.ComputeServerDTO;
import site.viosmash.compute.api.virtualMachine.VirtualMachineApi;
import site.viosmash.compute.api.virtualMachine.VirtualMachineDTO;
import site.viosmash.controller.port.vo.PortRespVO;
import site.viosmash.dal.dataobject.Network;
import site.viosmash.dal.dataobject.PortForwarding;
import site.viosmash.dal.dataobject.Router;
import site.viosmash.dal.repository.NetworkRepository;
import site.viosmash.dal.repository.PortRepository;
import site.viosmash.dal.repository.PortForwardingRepository;
import site.viosmash.dal.repository.RouterRepository;
import site.viosmash.network.agent.NetworkAgentService;
import site.viosmash.network.enums.DeviceEnum;
import site.viosmash.network.enums.PortType;
import site.viosmash.service.network.NetworkServiceImpl;
import site.viosmash.service.portForwarding.PortForwardingServiceImpl;
import viosmash.common.exception.Exceptional;
import viosmash.common.object.ObjectUtils;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

import static viosmash.common.exception.utils.ServiceUtils.exception;

/**
 * @author Nguyen Quang Phu
 * @since 14/12/2025
 */
@Component
@RequiredArgsConstructor
public class NetworkScheduleJob {

    private final ComputeServerApi computeServerApi;

    private final RouterRepository routerRepository;

    private final SshService sshService;

    private final PortRepository portRepository;

    private final NetworkAgentService networkAgentService;

    private final NetworkRepository networkRepository;

    private final PortForwardingRepository portForwardingRepository;

    private final VirtualMachineApi virtualMachineApi;

    @Scheduled(fixedRate = 30_000)
    public void checkRouter() {
        List<ComputeServerDTO> computeServers = computeServerApi.getList();
        if (CollectionUtils.isEmpty(computeServers)) return;
        List<Router> routers = routerRepository.findAll();
        if (CollectionUtils.isEmpty(routers)) return;

        for (ComputeServerDTO server : computeServers) {
            Node node = ObjectUtils.copy(server, Node.class);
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

    @Scheduled(fixedRate = 30_000)
    public void checkOvsNetwork() {
        List<Network> networks = this.networkRepository.findAll();
        for(Network network : networks) {
            List<ComputeServerDTO> computeServers = Exceptional.process(null, (x) -> {
                return computeServerApi.getList();
            }, List.of());
            for(ComputeServerDTO compute : computeServers) {
                Node node = ObjectUtils.copy(compute, Node.class);

                String scriptPath = "scripts/ovs-libvirt.sh";
                InputStream scriptStream = NetworkServiceImpl.class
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
        for(PortForwarding forwarding : portForwardings) {
            String scriptPath = "scripts/port-forwarding.sh";
            InputStream localScriptStream = PortForwardingServiceImpl.class
                    .getClassLoader()
                    .getResourceAsStream(scriptPath);

            VirtualMachineDTO vm = virtualMachineApi.findById(forwarding.getVmId());
            PortRespVO port = portRepository.findAllByKeyword(
                            router.getId(),
                            DeviceEnum.ROUTER.getValue()
                    ).stream().filter(r -> r.getIp() != null).findFirst()
                    .orElseThrow(() -> exception(404, "nat setup not implemented yet"));


            String parameters = String.format(
                    "%d %d %s %s %s",
                    forwarding.getServerPort(),
                    forwarding.getVmPort(),
                    router.getInstanceName(),
                    port.getIp(),
                    vm.getIp()
            );


            try {
                sshService.executeScript(ObjectUtils.copy(vm.getComputeServer(), Node.class), localScriptStream, parameters, "auto-port-forwarding.sh");
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }
    }

    private void createRouterPort(Router router, Node node) {
        List<PortRespVO> ports = this.portRepository.findAllByKeyword(router.getId(), DeviceEnum.ROUTER.getValue());
        for (PortRespVO port : ports) {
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

    @Scheduled(fixedRate = 30_000)
    public void autoMountVxlan() {

        List<Network> networks = this.networkRepository.findAll();
        List<ComputeServerDTO> servers = this.computeServerApi.getList();

        for (int i = 0; i < networks.size(); i++) {
            Network network = networks.get(i);

            for (int j = 0; j < servers.size(); j++) {
                ComputeServerDTO source = servers.get(j);

                StringBuilder commands = new StringBuilder();

                for (int k = 0; k < servers.size(); k++) {
                    ComputeServerDTO target = servers.get(k);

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
                            ObjectUtils.copy(source, Node.class),
                            commands.toString()
                    );
                }
            }
        }
    }
}