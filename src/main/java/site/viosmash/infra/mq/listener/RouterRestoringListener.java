package site.viosmash.infra.mq.listener;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import site.viosmash.infra.agent.NetworkAgentService;
import site.viosmash.infra.agent.Node;
import site.viosmash.infra.dto.response.PortResponse;
import site.viosmash.infra.entity.Router;
import site.viosmash.infra.entity.Server;
import site.viosmash.infra.mq.event.RouterRestoringEvent;
import site.viosmash.infra.repository.PortRepository;
import site.viosmash.infra.repository.RouterRepository;
import site.viosmash.infra.repository.ServerRepository;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.DeviceType;
import site.viosmash.infra.util.enums.PortType;
import site.viosmash.infra.util.enums.ServerType;
import site.viosmash.infra.util.enums.Status;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class RouterRestoringListener {

    ServerRepository serverRepository;

    RouterRepository routerRepository;

    PortRepository portRepository;

    NetworkAgentService networkAgentService;

    Util util;

    @Async("taskExecutor")
    @EventListener
    public void listen(RouterRestoringEvent event) {
        List<Server> servers = this.serverRepository.findAllByKeyword(ServerType.COMPUTE.getValue(), null, Status.ACTIVE.getValue());
        for (Server server : servers) {
            List<Router> routers = routerRepository.findAll();
            if (CollectionUtils.isEmpty(routers)) return;

            Node node = util.copy(server, Node.class);

            for (Router router : routers) {
                createRouterPort(router, node);
            }
        }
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
            }
        }
    }
}
