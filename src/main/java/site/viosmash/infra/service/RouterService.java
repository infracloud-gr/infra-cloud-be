package site.viosmash.infra.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.viosmash.infra.agent.NetworkAgentService;
import site.viosmash.infra.agent.Node;
import site.viosmash.infra.dto.request.RouterCreateRequest;
import site.viosmash.infra.dto.response.PortResponse;
import site.viosmash.infra.dto.response.RouterResponse;
import site.viosmash.infra.entity.Router;
import site.viosmash.infra.entity.Server;
import site.viosmash.infra.entity.User;
import site.viosmash.infra.repository.PortRepository;
import site.viosmash.infra.repository.RouterRepository;
import site.viosmash.infra.repository.ServerRepository;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.aspect.log.LogActivity;
import site.viosmash.infra.util.enums.Module;
import site.viosmash.infra.util.enums.*;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class RouterService {

    private final NetworkAgentService networkAgentService;

    private final RouterRepository routerRepository;

    private final ServerRepository serverRepository;

    private final PortRepository portRepository;

    private final Util util;

    @LogActivity(action = Action.CREATE, module = Module.ROUTER, description = "Tạo bộ định tuyến #{#request.name}")
    @Transactional
    public Router create(RouterCreateRequest request) {
        Optional<Router> routerOp = this.routerRepository.findByNetworkId(request.getNetworkId());
        if (routerOp.isPresent()) return routerOp.get();

        Router router = new Router()
                .setName(request.getName())
                .setType(request.getType())
                .setNetworkId(request.getNetworkId());
        this.routerRepository.save(router);

        return router;
    }

    @LogActivity(action = Action.UPDATE, module = Module.ROUTER, description = "Cập nhật bộ định tuyến #{#name}")
    public Router update(String id, String name) {
        Router router = routerRepository
                .findById(id)
                .orElseThrow(() -> new IllegalArgumentException("not found router with id: " + id));

        if (name != null && !name.isEmpty()) router.setName(name);

        this.routerRepository.save(router);
        return router;
    }

    @LogActivity(action = Action.DELETE, module = Module.ROUTER, description = "Xóa bộ định tuyến #{#id}")
    public void delete(String id) {
        Router router = routerRepository
                .findById(id)
                .orElseThrow(() -> new IllegalArgumentException("not found router with id: " + id));

        List<PortResponse> ports = this.portRepository.findAllByKeyword(
                router.getId(),
                DeviceType.ROUTER.getValue(),
                null
        );

        List<String> ovsPeerInterfaces = ports.stream().map(r -> r.getIface() + "-ovs").toList();

        this.portRepository.deleteAllById(ports.stream().map(PortResponse::getId).toList());
        this.routerRepository.delete(router);

        //should use status: DELETE then scheduled to delete
        deleteRouterInComputeServers(ovsPeerInterfaces, router.getInstanceName());
    }

    public RouterResponse getById(String id) {
        return this.routerRepository.findOneById(id)
                .orElseThrow(() -> new IllegalArgumentException("not found router with id: " + id));
    }

    public Page<RouterResponse> getList(Pageable pageable, String keyword, Integer type) {
        String userId = null;
        if (keyword == null) {
            keyword = "%%";
        } else {
            keyword = "%" + keyword.toLowerCase() + "%";
        }

        User user = util.getUser();
        if (user.getRoleType().equals(RoleType.USER.getValue())) {
            userId = user.getId();
        }

        return this.routerRepository.findAllByKeyword(pageable, keyword, type, userId);
    }

    private void deleteRouterInComputeServers(List<String> ovsPeerInterfaces, String routerInstance) {
        List<Server> computeServers = serverRepository.findAllByKeyword(
                ServerType.COMPUTE.getValue(),
                null,
                Status.ACTIVE.getValue()
        );

        for (Server server : computeServers) {
            networkAgentService.removeRouter(
                    util.copy(server, Node.class),
                    ovsPeerInterfaces,
                    routerInstance
            );
        }
    }
}