package site.viosmash.infra.service;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationContext;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import site.viosmash.infra.dto.request.ServerCreateRequest;
import site.viosmash.infra.dto.request.ServerUpdateRequest;
import site.viosmash.infra.dto.response.ServerResponse;
import site.viosmash.infra.entity.SSHKey;
import site.viosmash.infra.entity.Server;
import site.viosmash.infra.mq.event.RouterRestoringEvent;
import site.viosmash.infra.repository.SSHKeyRepository;
import site.viosmash.infra.repository.ServerRepository;

import site.viosmash.infra.util.aspect.log.LogActivity;
import site.viosmash.infra.util.enums.Action;
import site.viosmash.infra.util.enums.Module;

@Service
@Slf4j
@RequiredArgsConstructor
@FieldDefaults(makeFinal = true, level = AccessLevel.PRIVATE)
public class ServerService {

    ServerRepository serverRepository;

    SSHKeyRepository sshKeyRepository;

    ApplicationContext context;

    @LogActivity(action = Action.CREATE, module = Module.SERVER, description = "Tạo máy chủ #{#req.name}")
    public void create(ServerCreateRequest req) {
        Server server = new Server();
        server.setCpu(req.getCpu());
        server.setIp(req.getIp());
        server.setName(req.getName());
        server.setRam(req.getRam());
        server.setUsername(req.getUsername());
        server.setPublicDomain(req.getPrivateDomain());
        server.setPassword(req.getPassword());
        server.setType(req.getType());
        server.setMacAddress(req.getMacAddress());
        server.setRootDisk(req.getRootDisk());
        server.setSshPort(req.getSshPort());
        server.setPrivateIp(req.getPrivateIp());
        server.setPublicDomain(req.getPublicDomain());
        server.setPrivateDomain(req.getPrivateDomain());
        server.setUsedRam(0f);
        server.setUsedDisk(0f);
        server.setUsedCpu(0);

        if (req.getSshKeyId() != null && !req.getSshKeyId().isEmpty()) {
            SSHKey sshKey = this.sshKeyRepository.findById(req.getSshKeyId())
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy ssh key"));
            server.setSshPrivateKey(sshKey.getPrivateKey());
            server.setSshPublicKey(sshKey.getPublicKey());
            server.setSshKeyId(sshKey.getId());
        }

        serverRepository.save(server);
    }

    @LogActivity(action = Action.DELETE, module = Module.SERVER, description = "Xóa máy chủ #{#id}")
    public void delete(String id) {
    }

    @LogActivity(action = Action.UPDATE, module = Module.SERVER, description = "Cập nhật máy chủ #{#req.name}")
    public void update(String id, ServerUpdateRequest req) {
        Server server = this.serverRepository
                .findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy máy chủ"));

        if (req.getCpu() != null) server.setCpu(req.getCpu());

        if (req.getIp() != null && !req.getIp().isEmpty()) server.setIp(req.getIp());

        if (req.getName() != null && !req.getName().isEmpty()) server.setName(req.getName());

        if (req.getRam() != null) server.setRam(req.getRam());

        if (req.getUsername() != null && !req.getUsername().isEmpty()) server.setUsername(req.getUsername());

        if (req.getDomain() != null && !req.getDomain().isEmpty()) server.setPublicDomain(req.getDomain());

        if (req.getPassword() != null && !req.getPassword().isEmpty()) server.setPassword(req.getPassword());

        if (req.getType() != null) server.setType(req.getType());

        if (req.getMacAddress() != null && !req.getMacAddress().isEmpty()) server.setMacAddress(req.getMacAddress());

        if (req.getRootDisk() != null) server.setRootDisk(req.getRootDisk());

        if (req.getSshPort() != null) server.setSshPort(req.getSshPort());

        if (req.getSshKeyId() != null && !req.getSshKeyId().isEmpty()) {
            SSHKey sshKey = this.sshKeyRepository.findById(req.getSshKeyId())
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy ssh key"));
            server.setSshPrivateKey(sshKey.getPrivateKey());
            server.setSshPublicKey(sshKey.getPublicKey());
            server.setSshKeyId(sshKey.getId());
        }

        if (req.getPrivateIp() != null && !req.getPrivateIp().isEmpty()) server.setPrivateIp(req.getPrivateIp());

        if (req.getPrivateDomain() != null && !req.getPrivateDomain().isEmpty())
            server.setPrivateDomain(req.getPrivateDomain());

        if (req.getPublicDomain() != null && !req.getPublicDomain().isEmpty())
            server.setPublicDomain(req.getPublicDomain());

        this.serverRepository.save(server);
    }

    public Page<ServerResponse> getList(Pageable pageable, Integer type, String keyword, Integer status) {
        if (keyword != null) {
            keyword = "%" + keyword.toLowerCase() + "%";
        } else {
            keyword = "%%";
        }

        return serverRepository.findAllByKeyword(pageable, type, keyword, status);
    }

    public Server getById(String id) {
        return this.serverRepository.findById(id, null).orElse(null);
    }

    public void refresh() {
        context.publishEvent(new RouterRestoringEvent());
    }
}