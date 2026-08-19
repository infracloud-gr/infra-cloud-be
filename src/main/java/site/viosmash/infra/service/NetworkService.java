package site.viosmash.infra.service;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationContext;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import site.viosmash.infra.agent.NetworkAgentService;
import site.viosmash.infra.agent.Node;
import site.viosmash.infra.dto.request.NetworkCreateRequest;
import site.viosmash.infra.dto.request.NetworkUpdateRequest;
import site.viosmash.infra.dto.response.NetworkResponse;
import site.viosmash.infra.entity.Network;
import site.viosmash.infra.entity.Server;
import site.viosmash.infra.mq.event.NatEvent;
import site.viosmash.infra.repository.NetworkRepository;
import site.viosmash.infra.repository.ServerRepository;
import site.viosmash.infra.schedule.NetworkScheduleJob;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.Constant;
import site.viosmash.infra.util.aspect.log.LogActivity;
import site.viosmash.infra.util.enums.Action;
import site.viosmash.infra.util.enums.Module;
import site.viosmash.infra.util.enums.ServerType;
import site.viosmash.infra.util.enums.Status;

import java.io.IOException;
import java.io.InputStream;
import java.security.SecureRandom;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class NetworkService {

    private final NetworkRepository networkRepository;

    private final ServerRepository serverRepository;

    private final NetworkAgentService networkAgentService;

    private final Util util;

    private final ApplicationContext context;

    @LogActivity(action = Action.CREATE, module = Module.NETWORK, description = "Tạo mạng ảo #{#req.name}")
    public Network create(NetworkCreateRequest req) {
        Network network = util.copy(req, Network.class);
        String code = UUID.randomUUID().toString().substring(0, 6);
        while (networkRepository.findByCode(code).isPresent()) {
            code = UUID.randomUUID().toString().substring(0, 6);
        }
        network.setCode(code);

        SecureRandom random = new SecureRandom();
        int minVni = 1;
        int maxVni = 16_777_214;
        int vxlanId = random.nextInt(maxVni - minVni + 1) + minVni;
        while (networkRepository.findByVxlanId(vxlanId).isPresent()) {
            vxlanId = random.nextInt(maxVni - minVni + 1) + minVni;
        }
        network.setVxlanId(vxlanId);
        network.setIsEnableNat(req.getIsEnableNat() == null ? 0 : req.getIsEnableNat());

        this.networkRepository.save(network);

        List<Server> computeServers = serverRepository.findAllByKeyword(ServerType.COMPUTE.getValue(), null, Status.ACTIVE.getValue());
        for (Server compute : computeServers) {
            networkAgentService.createNetwork(util.copy(compute, Node.class), network);
        }

        NatEvent event = new NatEvent();
        event.setNetworkId(network.getId());
        event.setIsEnableNat(network.getIsEnableNat());
        context.publishEvent(event);

        return network;
    }

    public Page<NetworkResponse> getList(String keyword, Pageable pageable) {
        String userId = null;
        if (keyword != null) {
            keyword = "%" + keyword.toLowerCase() + "%";
        } else {
            keyword = "%%";
        }

        return this.networkRepository.findAllByKeyword(pageable, keyword, userId);
    }

    @LogActivity(action = Action.DELETE, module = Module.NETWORK, description = "Xóa mạng ảo #{#networkId}")
    public void delete(String networkId) {
        this.networkRepository.deleteById(networkId);
    }


    @LogActivity(action = Action.UPDATE, module = Module.NETWORK, description = "Cập nhật mạng ảo #{#result.name}")
    public Network update(String networkId, NetworkUpdateRequest req) {
        Network network = this.networkRepository.findById(networkId).orElseThrow(() -> new IllegalArgumentException("not found network with id: " + networkId));

        if (req.getName() != null && !req.getName().isEmpty()) {
            network.setName(req.getName());
        }

        network.setIsEnableNat(req.getIsEnableNat() == null ? 0 : req.getIsEnableNat());

        NatEvent event = new NatEvent();
        event.setNetworkId(network.getId());
        event.setIsEnableNat(network.getIsEnableNat());
        context.publishEvent(event);

        this.networkRepository.save(network);
        return network;
    }

    public NetworkResponse getById(String id) {
        return networkRepository.findOneById(id);
    }
}