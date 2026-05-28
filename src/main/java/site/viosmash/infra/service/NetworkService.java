package site.viosmash.infra.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import site.viosmash.infra.dto.request.NetworkCreateRequest;
import site.viosmash.infra.dto.request.NetworkUpdateRequest;
import site.viosmash.infra.dto.response.NetworkResponse;
import site.viosmash.infra.entity.Network;
import site.viosmash.infra.repository.NetworkRepository;
import site.viosmash.infra.repository.ServerRepository;
import site.viosmash.infra.util.Util;

import java.security.SecureRandom;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class NetworkService {

    private final NetworkRepository networkRepository;

    private final ServerRepository serverRepository;

    private final SshService sshService;

    private final Util util;

    public Network create(NetworkCreateRequest req) {
        Network network = util.copy(req, Network.class);
        String code = UUID.randomUUID().toString().substring(0, 6);
        while(networkRepository.findByCode(code).isPresent()) {
            code = UUID.randomUUID().toString().substring(0, 6);
        }
        network.setCode(code);

        SecureRandom random = new SecureRandom();
        int minVni = 1;
        int maxVni = 16_777_214;
        int vxlanId = random.nextInt(maxVni - minVni + 1) + minVni;
        while(networkRepository.findByVxlanId(vxlanId).isPresent()) {
            vxlanId = random.nextInt(maxVni - minVni + 1) + minVni;
        }
        network.setVxlanId(vxlanId);

        this.networkRepository.save(network);

        return network;
    }

    public Page<NetworkResponse> getList(String keyword, Pageable pageable) {
        String userId = null;
        if(keyword != null) {
            keyword = "%" + keyword.toLowerCase() + "%";
        } else {
            keyword = "%%";
        }

        return this.networkRepository.findAllByKeyword(pageable, keyword, userId);
    }

    public void delete(String networkId) {
        this.networkRepository.deleteById(networkId);
    }


    public Network update(String networkId, NetworkUpdateRequest req) {
        Network network = this.networkRepository.findById(networkId).orElseThrow(() -> new IllegalArgumentException("not found network with id: " + networkId));

        if(req.getName() != null && !req.getName().isEmpty()) {
            network.setName(req.getName());
        }

        this.networkRepository.save(network);
        return network;
    }

    public NetworkResponse getById(String id) {
        return networkRepository.findOneById(id);
    }
}