package site.viosmash.infra.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import site.viosmash.infra.dto.request.ServerCreateRequest;
import site.viosmash.infra.dto.request.ServerUpdateRequest;
import site.viosmash.infra.dto.response.ServerResponse;
import site.viosmash.infra.entity.Server;
import site.viosmash.infra.repository.ServerRepository;

@Service
@RequiredArgsConstructor
public class ServerService {

    private final ServerRepository serverRepository;

    public void create(ServerCreateRequest req) {

        Server server = new Server();
        server.setCpu(req.getCpu());
        server.setIp(req.getIp());
        server.setName(req.getName());
        server.setRam(req.getRam());
        server.setUsername(req.getUsername());
        server.setDomain(req.getDomain());
        server.setPassword(req.getPassword());
        server.setType(req.getType());
        server.setMacAddress(req.getMacAddress());
        server.setRootDisk(req.getRootDisk());
        server.setSshPort(req.getSshPort());
        server.setSshPrivateKey(req.getSshPrivateKey());

        serverRepository.save(server);
    }

    public void delete(String id) {
    }

    public Server update(String id, ServerUpdateRequest req) {
        return null;
    }

    public Page<ServerResponse> getList(Pageable pageable, Integer type, String keyword, Integer status) {
        if(keyword != null) {
            keyword = "%" + keyword.toLowerCase() + "%";
        } else {
            keyword = "%%";
        }

        return serverRepository.findAllByKeyword(pageable, type, keyword, status);
    }

    public ServerResponse getById(String id) {
        return null;
    }
}