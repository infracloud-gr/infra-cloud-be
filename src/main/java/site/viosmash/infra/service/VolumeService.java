package site.viosmash.infra.service;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.viosmash.infra.dto.request.VolumeCreatedRequest;
import site.viosmash.infra.dto.response.VolumeResponse;
import site.viosmash.infra.entity.Volume;
import site.viosmash.infra.repository.ServerRepository;
import site.viosmash.infra.repository.VolumeRepository;


@Service
@RequiredArgsConstructor
public class VolumeService {

    @Getter
    private final VolumeRepository volumeRepository;

    private final ServerRepository serverRepository;

    private final VolumeAgent volumeAgent;

    private final VirtualMachineAgent virtualAgentService;

    private final VirtualMachineApi virtualMachineApi;

    public Volume create(VolumeCreatedRequest req) {

        StorageServer storageServer = storageServerRepository
                .findAllBySize(req.getSizeGB())
                .stream()
                .findFirst()
                .orElseThrow(() -> new ServiceException(404, "not found server fits requirement"));

        Volume volume = ObjectUtils.copy(req, Volume.class).setStorageServerId(storageServer.getId());

        if(req.getVmId() != null && req.getVmId().isEmpty()) {
            volume.setStatus(VolumeStatus.AVAILABLE.getValue());
        } else {
            volume.setVirtualMachineId(req.getVmId())
                    .setStatus(VolumeStatus.IN_USE.getValue());
        }

        this.volumeRepository.save(volume);
        if(req.getType() == VolumeType.DATA_DISK.getValue()) {
            this.volumeAgent.create(
                    ObjectUtils.copy(storageServer, Node.class),
                    volume.getFullPath(),
                    volume.getSizeGB()
            );
            storageServer.setUsedDisk(storageServer.getUsedDisk() + volume.getSizeGB());
            this.storageServerRepository.save(storageServer);
        }
        return volume;
    }

    public Page<VolumeResponse> getList(Pageable pageable, Integer status, String vmId) {
        String userId = null;

        if(vmId != null && vmId.isEmpty()) {
            vmId = null;
        }

        return volumeRepository.findAllByKeyword(pageable, status, vmId, userId);
    }

    public void resize(String volumeId, int sizeGB) {
        Volume volume = this.volumeRepository.findById(volumeId)
                .orElseThrow(() -> new ServiceException(404, "not found volume"));

        volume.resize(sizeGB);

        this.volumeRepository.save(volume);

        StorageServer storageServer = this.storageServerRepository
                .findById(volume.getStorageServerId())
                .orElseThrow(() -> new ServiceException(404, "not found storage server"));

        volumeAgent.size(ObjectUtils.copy(storageServer, Node.class), volume.getFullPath(), sizeGB);
    }

    public void delete(String volumeId, Boolean forcedDelete) {
        Volume volume = this.volumeRepository.findById(volumeId)
                .orElseThrow(() -> new ServiceException(404, "not found volume"));

        if(volume.getStatus() == VolumeStatus.IN_USE.getValue() && !forcedDelete) {
            throw new ServiceException(HttpStatus.FORBIDDEN.value(), "volume is used by another machine");
        }
        StorageServer storageServer = this.storageServerRepository
                .findById(volume.getStorageServerId())
                .orElseThrow(() -> new ServiceException(404, "not found storage server"));

        storageServer.setUsedDisk(storageServer.getUsedDisk() - volume.getSizeGB());


        this.volumeRepository.delete(volume);
        this.storageServerRepository.save(storageServer);
        this.volumeAgent.delete(ObjectUtils.copy(storageServer, Node.class), volume.getFullPath());
    }

    public void attach(String volumeId, String vmId) {
        Volume volume = this.volumeRepository
                .findById(volumeId)
                .orElseThrow(() -> new ServiceException(404, "not found volume"));

        if(volume.getStatus() == VolumeStatus.IN_USE.getValue()) {
            throw new ServiceException(500, "volume has used");
        }
        volume.setVirtualMachineId(vmId).setStatus(VolumeStatus.IN_USE.getValue());
        this.volumeRepository.save(volume);

        checkNfs(volume.getStorageServerId());

        VirtualMachineDTO vm = virtualMachineApi.findById(vmId);
        virtualAgentService.attachVolume(ObjectUtils.copy(vm.getComputeServer(), Node.class), vmId, volume.getFullPath());
    }

    private void checkNfs(String storageServerId) {
        StorageServer storageServer = this.storageServerRepository.findById(storageServerId)
                .orElseThrow(() -> new ServiceException(404, "not found storage server"));
        this.volumeAgent.checkExportNfsHeath(ObjectUtils.copy(storageServer, Node.class));
    }

    public void detach(String volumeId, String vmId) {

    }

    public VolumeDTO checkResize(String volumeId, Integer diskSize) {

        VolumeDTO volumeDTO = new VolumeDTO();
        Volume volume = this.volumeRepository.findById(volumeId)
                .orElseThrow(() -> exception(404, "not found volume with id: " + volumeId));

        StorageServer storage = storageServerRepository.findByIdAndStatus(volume.getStorageServerId(), Status.ACTIVE.getValue());
        if(storage == null) {
            throw exception(404, "not found storage server with id: " + volume.getStorageServerId());
        }

        int diff = diskSize - volume.getSizeGB();
        if (storage.getRootDisk() - storage.getUsedDisk() >= diff) {
            volumeDTO = Util.copyObject(volume, VolumeDTO.class);
            return volumeDTO;
        } else {
            StorageServer bestStorage = this.storageServerRepository.findBestStorage(diskSize);
            if(bestStorage == null) {
                throw exception(400, "Can't find storage server enough size");
            }

            // migrate
            volume.setStorageServerId(bestStorage.getId());
            volumeDTO.setStorageServer(Util.copyObject(bestStorage, StorageServerDTO.class));
            volumeDTO.setId(volumeId);
            volumeDTO.setMountPath(volume.getFullMountPath());
            volumeDTO.setPath(volume.getFullPath());
            return volumeDTO;
        }
    }

    @Transactional
    public void updateSize(String volumeId, Integer diskSize, String storageServerId) {
        Volume volume = this.volumeRepository.findById(volumeId).orElseThrow(() -> exception(404, "not found volume with id: " + volumeId));

        StorageServer ss1 = storageServerRepository.findByIdAndStatus(volume.getStorageServerId(), Status.ACTIVE.getValue());
        StorageServer storageServer = storageServerRepository.findByIdAndStatus(storageServerId, Status.ACTIVE.getValue());

        if(storageServer == null) {
            ss1.setUsedDisk(ss1.getUsedDisk() + diskSize - volume.getSizeGB());
        } else {
            storageServer.setUsedDisk(storageServer.getUsedDisk() + diskSize);
            ss1.setUsedDisk(ss1.getUsedDisk() - volume.getSizeGB());
        }

        volume.setSizeGB(diskSize);

        this.volumeRepository.save(volume);
        storageServerRepository.save(ss1);
        if(storageServer != null) storageServerRepository.save(storageServer);
    }
}