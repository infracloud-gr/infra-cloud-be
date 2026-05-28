package site.viosmash.infra.service;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.viosmash.infra.agent.Node;
import site.viosmash.infra.agent.VirtualMachineAgent;
import site.viosmash.infra.agent.VolumeAgent;
import site.viosmash.infra.dto.request.VolumeCreatedRequest;
import site.viosmash.infra.dto.response.ServerResponse;
import site.viosmash.infra.dto.response.VirtualMachineResponse;
import site.viosmash.infra.dto.response.VolumeResponse;
import site.viosmash.infra.entity.Server;
import site.viosmash.infra.entity.Volume;
import site.viosmash.infra.repository.ServerRepository;
import site.viosmash.infra.repository.VirtualMachineRepository;
import site.viosmash.infra.repository.VolumeRepository;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.Status;
import site.viosmash.infra.util.enums.VolumeStatus;


@Service
@RequiredArgsConstructor
public class VolumeService {

    @Getter
    private final VolumeRepository volumeRepository;

    private final ServerRepository serverRepository;

    private final VolumeAgent volumeAgent;

    private final VirtualMachineAgent virtualAgentService;

    private final VirtualMachineRepository virtualMachineRepository;

    private final Util util;

    @Transactional
    public Volume create(VolumeCreatedRequest req) {

        Server storageServer = serverRepository.findBestStorageServerBySize(req.getSizeGB())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy máy chủ lưu trữ hợp lệ"));

        Volume volume = new Volume()
                .setSizeGB(req.getSizeGB())
                .setStorageServerId(storageServer.getId())
                .setName(req.getName())
                .setType(req.getType())
                .setDescription(req.getDescription());

        storageServer.setUsedDisk(storageServer.getUsedDisk() + req.getSizeGB());

        this.volumeRepository.save(volume);
        this.serverRepository.save(storageServer);
        return volume;
    }

    public Page<VolumeResponse> getList(Pageable pageable, Integer status, String vmId) {
        String userId = null;

        if (vmId != null && vmId.isEmpty()) {
            vmId = null;
        }

        return volumeRepository.findAllByKeyword(pageable, status, vmId, userId);
    }

    public void resize(String volumeId, int sizeGB) {
        Volume volume = this.volumeRepository
                .findById(volumeId)
                .orElseThrow(() -> new IllegalArgumentException("not found volume with id: " + volumeId));

        volume.resize(sizeGB);

        this.volumeRepository.save(volume);

        Server storageServer = this.serverRepository
                .findById(volume.getStorageServerId())
                .orElseThrow(() -> new IllegalArgumentException("not found storage server"));

        volumeAgent.size(util.copy(storageServer, Node.class), volume.getFullPath(), sizeGB);
    }

    public void delete(String volumeId, Boolean forcedDelete) {
        Volume volume = this.volumeRepository.findById(volumeId)
                .orElseThrow(() -> new IllegalArgumentException("not found volume"));

        if (volume.getStatus() == VolumeStatus.IN_USE.getValue() && !forcedDelete) {
            throw new IllegalArgumentException("volume is used by another machine");
        }
        Server storageServer = this.serverRepository
                .findById(volume.getStorageServerId())
                .orElseThrow(() -> new IllegalArgumentException("not found storage server"));

        storageServer.setUsedDisk(storageServer.getUsedDisk() - volume.getSizeGB());


        this.volumeRepository.delete(volume);
        this.serverRepository.save(storageServer);
        this.volumeAgent.delete(util.copy(storageServer, Node.class), volume.getFullPath());
    }

    public void attach(String volumeId, String vmId) {
        Volume volume = this.volumeRepository
                .findById(volumeId)
                .orElseThrow(() -> new IllegalArgumentException("not found volume"));

        if (volume.getStatus() == VolumeStatus.IN_USE.getValue()) {
            throw new IllegalArgumentException("volume has used");
        }
        volume.setVirtualMachineId(vmId).setStatus(VolumeStatus.IN_USE.getValue());
        this.volumeRepository.save(volume);

        checkNfs(volume.getStorageServerId());

        VirtualMachineResponse vm = virtualMachineRepository.findOneById(vmId)
                .orElseThrow(() -> new IllegalArgumentException("not found vm with id: " + vmId));
        virtualAgentService.attachVolume(util.copy(vm.getComputeServer(), Node.class), vmId, volume.getFullPath());
    }

    private void checkNfs(String storageServerId) {
        Server storageServer = this.serverRepository
                .findById(storageServerId, Status.ACTIVE.getValue())
                .orElseThrow(() -> new IllegalArgumentException("not found storage server"));
        this.volumeAgent.checkExportNfsHeath(util.copy(storageServer, Node.class));
    }

    public void detach(String volumeId, String vmId) {

    }

    public VolumeResponse checkResize(String volumeId, Integer diskSize) {
        VolumeResponse volumeDTO = new VolumeResponse();

        Volume volume = this.volumeRepository
                .findById(volumeId)
                .orElseThrow(() -> new IllegalArgumentException("not found volume with id: " + volumeId));

        ServerResponse storage = serverRepository
                .findOneByIdAndStatus(volume.getStorageServerId(), Status.ACTIVE.getValue())
                .orElseThrow(() -> new IllegalArgumentException("not found server with id: " + volume.getStorageServerId()));

        if (storage == null) {
            throw new IllegalArgumentException("not found storage server with id: " + volume.getStorageServerId());
        }

        int diff = diskSize - volume.getSizeGB();
        if (storage.getRootDisk() - storage.getUsedDisk() >= diff) {
            volumeDTO = util.copy(volume, VolumeResponse.class);
            return volumeDTO;
        } else {
            Server bestStorage = this.serverRepository.findBestStorageServerBySize(diskSize)
                    .orElseThrow(() -> new IllegalArgumentException("Can't find storage server enough size"));

            // migrate
            volume.setStorageServerId(bestStorage.getId());
            volumeDTO.setStorageServer(util.copy(bestStorage, ServerResponse.class));
            volumeDTO.setId(volumeId);
            return volumeDTO;
        }
    }

    @Transactional
    public void updateSize(String volumeId, Integer diskSize, String storageServerId) {
        Volume volume = this.volumeRepository.findById(volumeId).orElseThrow(() -> new IllegalArgumentException("not found volume with id: " + volumeId));

        Server ss1 = serverRepository.findById(volume.getStorageServerId(), Status.ACTIVE.getValue())
                .orElse(null);
        Server storageServer = serverRepository.findById(storageServerId, Status.ACTIVE.getValue())
                .orElse(null);

        if (ss1 == null && storageServer == null) {
            throw new IllegalArgumentException("cant update vm size because both server not found");
        }

        if (storageServer == null) {
            ss1.setUsedDisk(ss1.getUsedDisk() + diskSize - volume.getSizeGB());
        } else {
            storageServer.setUsedDisk(storageServer.getUsedDisk() + diskSize);
            ss1.setUsedDisk(ss1.getUsedDisk() - volume.getSizeGB());
        }

        volume.setSizeGB(diskSize);

        this.volumeRepository.save(volume);
        serverRepository.save(ss1);
        if (storageServer != null) serverRepository.save(storageServer);
    }
}