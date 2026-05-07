package site.viosmash.infra.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.viosmash.infra.dto.request.RouterCreateRequest;
import site.viosmash.infra.dto.response.PortResponse;
import site.viosmash.infra.dto.response.RouterResponse;
import site.viosmash.infra.entity.Router;
import site.viosmash.infra.repository.PortRepository;
import site.viosmash.infra.repository.RouterRepository;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class RouterService {

    private final NetworkAgentService networkAgentService;

    private final RouterRepository routerRepository;

    private final ComputeServerApi computeServerApi;

    private final PortRepository portRepository;

    private final SshService sshService;

    private final PortService portService;

    @Transactional
    public Router create(RouterCreateRequest request) {
        Optional<Router> routerOp = this.routerRepository.findByNetworkId(request.getNetworkId());
        if(routerOp.isPresent()) return routerOp.get();

        Router router = new Router().setName(request.getName())
                .setType(request.getType())
                .setNetworkId(request.getNetworkId());
        this.routerRepository.save(router);

        return router;
    }



    public Router update(String id, String name) {
        Router router = routerRepository.findById(id).orElseThrow(() -> exception(404, "not found router with id: " + id));

        if(name != null && !name.isEmpty()) router.setName(name);

        this.routerRepository.save(router);
        return router;
    }

    public void delete(String id) {
        Router router = routerRepository.findById(id).orElseThrow(() -> exception(404, "not found router with id: " + id));
        List<PortResponse> ports = this.portRepository.findAllByKeyword(
                router.getId(),
                DeviceEnum.ROUTER.getValue()
        );

        List<String> ovsPeerInterfaces = CollUtils.convertList(ports, port -> {
            return port.getIface() + "-ovs";
        });

        this.portRepository.deleteAllById(CollUtils.convertList(ports, p -> p.getId()));
        this.routerRepository.delete(router);
        deleteRouterInComputeServers(ovsPeerInterfaces, router.getInstanceName());

    }

    public RouterResponse getById(String id) {
        return this.routerRepository.findOneById(id)
                .orElseThrow(() -> exception(404, "not found router with id: " + id));
    }

    public Page<RouterResponse> getList(Pageable pageable, String keyword, Integer type) {
        String user = null;
        if(keyword == null) {
            keyword = "%%";
        } else {
            keyword = "%" + keyword.toLowerCase() + "%";
        }

        return this.routerRepository.findAllByKeyword(pageable, keyword, type, user);
    }

    private void deleteRouterInComputeServers(List<String> ovsPeerInterfaces,
                                              String routerInstance) {
        List<ComputeServerDTO> computeServers = computeServerApi.getList();

        CollUtils.convertList(computeServers, server -> {
            return networkAgentService.removeRouter(
                    ObjectUtils.copy(server, Node.class),
                    ovsPeerInterfaces,
                    routerInstance
            );
        });
    }
}