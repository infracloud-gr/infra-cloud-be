package site.viosmash.infra.mq.listener;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import site.viosmash.infra.agent.NetworkAgentService;
import site.viosmash.infra.agent.Node;
import site.viosmash.infra.dto.response.PortResponse;
import site.viosmash.infra.dto.response.VirtualMachineResponse;
import site.viosmash.infra.entity.Port;
import site.viosmash.infra.entity.PortForwarding;
import site.viosmash.infra.entity.Router;
import site.viosmash.infra.entity.Server;
import site.viosmash.infra.mq.event.ServerRunningEvent;
import site.viosmash.infra.repository.*;
import site.viosmash.infra.schedule.NetworkScheduleJob;
import site.viosmash.infra.service.SshService;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.Constant;
import site.viosmash.infra.util.enums.DeviceType;
import site.viosmash.infra.util.enums.PortType;
import site.viosmash.infra.util.enums.Status;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.UUID;

/**
 * @author Phu
 * @since 24/07/2026
 * @implSpec Init network, router, port forwarding when server is started from shutdown state
 */
@Component
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ServerRunningListener {

    ServerRepository serverRepository;

    RouterRepository routerRepository;

    SshService sshService;

    PortRepository portRepository;

    NetworkAgentService networkAgentService;

    PortForwardingRepository portForwardingRepository;

    VirtualMachineRepository virtualMachineRepository;

    Util util;

    @Async("taskExecutor")
    @EventListener
    public void listen(ServerRunningEvent event) {
        Server server = this.serverRepository.findById(event.getServerId()).orElseThrow(() -> new IllegalArgumentException("Not found server with id: " + event.getServerId()));

        List<Router> routers = routerRepository.findAll();
        if (CollectionUtils.isEmpty(routers)) return;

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
        server.setStatus(Status.ACTIVE.getValue());
        server.setIsRestored(false);

        serverRepository.save(server);
    }

    private void createRouterPort(Router router, Node node) {
        List<PortResponse> ports = portRepository.findAllByKeyword(router.getId(), DeviceType.ROUTER.getValue(), null);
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
}
