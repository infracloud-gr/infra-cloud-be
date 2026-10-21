package site.viosmash.infra.service;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.viosmash.infra.agent.Node;
import site.viosmash.infra.agent.VolumeAgent;
import site.viosmash.infra.dto.request.AttachVolumeRequest;
import site.viosmash.infra.dto.request.DetachVolumeRequest;
import site.viosmash.infra.dto.request.VolumeCreatedRequest;
import site.viosmash.infra.dto.request.VolumeResizeRequest;
import site.viosmash.infra.dto.response.VirtualMachineResponse;
import site.viosmash.infra.dto.response.VolumeResponse;
import site.viosmash.infra.entity.Server;
import site.viosmash.infra.entity.User;
import site.viosmash.infra.entity.Volume;
import site.viosmash.infra.mq.event.VolumeEvent;
import site.viosmash.infra.repository.ServerRepository;
import site.viosmash.infra.repository.VirtualMachineRepository;
import site.viosmash.infra.repository.VolumeRepository;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.*;
import site.viosmash.infra.util.aspect.log.LogActivity;
import site.viosmash.infra.util.enums.Module;
import site.viosmash.infra.util.enums.*;


@Service
@RequiredArgsConstructor
public class VolumeService {

    @Getter
    private final VolumeRepository volumeRepository;

    private final ServerRepository serverRepository;

    @Getter
    private final VolumeAgent volumeAgent;

    private final VirtualMachineRepository virtualMachineRepository;

    private final Util util;

    @LogActivity(action = Action.CREATE, module = Module.VOLUME, description = "Tạo ổ cứng #{#req.name}")
    @Transactional
    public Volume create(VolumeCreatedRequest req) {
        Volume volume = new Volume()
                .setSizeGB(req.getSizeGB())
                .setName(req.getName())
                .setType(VolumeType.DATA_DISK.getValue())
                .setDescription(req.getDescription());
        volume.setStatus(VolumeStatus.AVAILABLE.getValue());

        Server server = serverRepository.findAllByKeyword(ServerType.COMPUTE.getValue(), null, Status.ACTIVE.getValue())
                .stream().findAny()
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy máy chủ ảo hóa"));

        volumeAgent.create(util.copy(server, Node.class), volume.getImage(), volume.getSizeGB());
        this.volumeRepository.save(volume);
        return volume;
    }

    public Page<VolumeResponse> getList(Pageable pageable, Integer status, String vmId) {
        String userId = null;

        User user = util.getUser();
        if (user.getRoleType().equals(RoleType.USER.getValue())) {
            userId = user.getId();
        }

        if (vmId != null && vmId.isEmpty()) {
            vmId = null;
        }

        return volumeRepository.findAllByKeyword(pageable, status, vmId, userId);
    }

    @LogActivity(action = Action.UPDATE, module = Module.VOLUME, description = "Thay đổi kích thước ổ cứng #{#request.volumeId} thành #{#request.sizeGB}GB")
    @Transactional
    public void resize(VolumeResizeRequest request) {
        Volume volume = this.volumeRepository
                .findById(request.getVolumeId())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy ổ cứng"));

        if (volume.getStatus() == VolumeStatus.AVAILABLE.getValue()) {
            throw new IllegalArgumentException("Hãy tách ổ cứng trước khi thay đổi kích thước.");
        }

        if (volume.getSizeGB() < request.getSizeGB()) {
            throw new IllegalArgumentException("Không thể thay đổi kích thước nhỏ hơn kích trước trước đó");
        }
        volume.setSizeGB(request.getSizeGB());

        VirtualMachineResponse virtualMachineResponse = virtualMachineRepository
                .findOneById(volume.getVirtualMachineId())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy máy ảo với id: " + volume.getVirtualMachineId()));

        volumeAgent.resize(util.copy(virtualMachineResponse.getComputeServer(), Node.class), volume.getImage(), volume.getSizeGB());
        this.volumeRepository.save(volume);
    }

    @LogActivity(action = Action.DELETE, module = Module.VOLUME, description = "Xóa ổ cứng #{#volumeId}")
    public void delete(String volumeId, Boolean forced) {
        Volume volume = this.volumeRepository
                .findById(volumeId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy ổ cứng"));

        if (!forced && (volume.getStatus() != VolumeStatus.AVAILABLE.getValue() || volume.getVirtualMachineId() != null)) {
            throw new IllegalArgumentException("Ổ cứng đang được sử dụng bới máy ảo, hãy tách trước khi xóa");
        }

        Server server = serverRepository.findAllByKeyword(ServerType.COMPUTE.getValue(), null, Status.ACTIVE.getValue())
                .stream().findAny()
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy máy chủ ảo hóa"));

        volumeAgent.delete(util.copy(server, Node.class), volume.getImage());
        this.volumeRepository.delete(volume);
    }

    @LogActivity(action = Action.UPDATE, module = Module.VOLUME, description = "Gắn ổ cứng #{#request.id} vào máy ảo #{#request.vmId}")
    @Transactional
    public void attach(AttachVolumeRequest request) {
        Volume volume = this.volumeRepository
                .findById(request.getId())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy ổ cứng"));

        if (volume.getStatus() == VolumeStatus.IN_USE.getValue()) {
            throw new IllegalArgumentException("Ổ cứng đã được sử dụng");
        }

        volume.setVirtualMachineId(request.getVmId()).setStatus(VolumeStatus.IN_USE.getValue());
        this.volumeRepository.save(volume);

        VirtualMachineResponse vm = virtualMachineRepository
                .findOneById(request.getVmId())
                .orElseThrow(() -> new IllegalArgumentException("not found vm with id: " + request.getVmId()));

        volumeAgent.attach(
                util.copy(vm.getComputeServer(), Node.class),
                request.getVmId(),
                volume.getImage(),
                VolumeEvent.builder().volumeId(volume.getId()).action(1).build()
        );
    }

    @LogActivity(action = Action.UPDATE, module = Module.VOLUME, description = "Tách ổ cứng #{#request.id} khỏi máy ảo #{#request.vmId}")
    @Transactional
    public void detach(DetachVolumeRequest request) {
        Volume volume = this.volumeRepository
                .findById(request.getId())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy ổ cứng"));

        if (volume.getStatus() == VolumeStatus.AVAILABLE.getValue()) {
            throw new IllegalArgumentException("Ổ cứng chưa được sử dụng nên không thể tách ổ");
        }

        volume.setVirtualMachineId(null).setStatus(VolumeStatus.AVAILABLE.getValue());
        this.volumeRepository.save(volume);

        VirtualMachineResponse vm = virtualMachineRepository
                .findOneById(request.getVmId())
                .orElseThrow(() -> new IllegalArgumentException("not found vm with id: " + request.getVmId()));

        volumeAgent.detach(
                util.copy(vm.getComputeServer(), Node.class),
                request.getVmId(),
                volume.getImage(),
                VolumeEvent.builder().volumeId(volume.getId()).action(1).build()
        );
    }
}