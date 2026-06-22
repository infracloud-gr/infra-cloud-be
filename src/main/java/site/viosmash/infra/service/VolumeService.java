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
import site.viosmash.infra.dto.request.AttachVolumeRequest;
import site.viosmash.infra.dto.request.DetachVolumeRequest;
import site.viosmash.infra.dto.request.ResizeVolumeRequest;
import site.viosmash.infra.dto.request.VolumeCreatedRequest;
import site.viosmash.infra.dto.response.ServerResponse;
import site.viosmash.infra.dto.response.VirtualMachineResponse;
import site.viosmash.infra.dto.response.VolumeResponse;
import site.viosmash.infra.entity.Server;
import site.viosmash.infra.entity.Volume;
import site.viosmash.infra.mq.event.VolumeEvent;
import site.viosmash.infra.repository.ServerRepository;
import site.viosmash.infra.repository.VirtualMachineRepository;
import site.viosmash.infra.repository.VolumeRepository;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.Status;
import site.viosmash.infra.util.enums.VolumeStatus;
import site.viosmash.infra.util.enums.VolumeType;


@Service
@RequiredArgsConstructor
public class VolumeService {

    @Getter
    private final VolumeRepository volumeRepository;

    private final ServerRepository serverRepository;

    private final VolumeAgent volumeAgent;

    private final VirtualMachineRepository virtualMachineRepository;

    private final Util util;

    @Transactional
    public Volume create(VolumeCreatedRequest req) {
        Volume volume = new Volume()
                .setSizeGB(req.getSizeGB())
                .setName(req.getName())
                .setType(VolumeType.DATA_DISK.getValue())
                .setDescription(req.getDescription());
        volume.setStatus(VolumeStatus.AVAILABLE.getValue());

        this.volumeRepository.save(volume);
        return volume;
    }

    public Page<VolumeResponse> getList(Pageable pageable, Integer status, String vmId) {
        String userId = null;

        if (vmId != null && vmId.isEmpty()) {
            vmId = null;
        }

        return volumeRepository.findAllByKeyword(pageable, status, vmId, userId);
    }

    public void resize(ResizeVolumeRequest request) {
        Volume volume = this.volumeRepository
                .findById(request.getVolumeId())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy ổ cứng"));

        if (volume.getSizeGB() < request.getSizeGB()) {
            throw new IllegalArgumentException("Không thể thay đổi kích thước nhỏ hơn kích trước trước đó");
        }
        volume.setSizeGB(request.getSizeGB());
        this.volumeRepository.save(volume);



        String command = """
        """;
//        volumeAgent.resize();
    }

    public void delete(String volumeId, Boolean forcedDelete) {
        Volume volume = this.volumeRepository.findById(volumeId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy ổ cứng"));

        if (volume.getStatus() != VolumeStatus.AVAILABLE.getValue() || volume.getVirtualMachineId() != null) {
            throw new IllegalArgumentException("Ổ cứng đang được sử dụng bới máy ảo, hãy tách trước khi xóa");
        }

        //handle delete
        this.volumeRepository.delete(volume);
    }

    public void attach(AttachVolumeRequest request) {
        Volume volume = this.volumeRepository
                .findById(request.getVolumeId())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy ổ cứng"));

        if (volume.getStatus() == VolumeStatus.IN_USE.getValue()) {
            throw new IllegalArgumentException("Ổ cứng đã được sử dụng");
        }

        volume.setVirtualMachineId(request.getVolumeId()).setStatus(VolumeStatus.ATTACHING.getValue());
        this.volumeRepository.save(volume);

        VirtualMachineResponse vm = virtualMachineRepository
                .findOneById(request.getVmId())
                .orElseThrow(() -> new IllegalArgumentException("not found vm with id: " + request.getVmId()));

        String dataImage = "volume-pool/" + volume.getId();
        String command = String.format("""
            rbd create %s --size %dG
            virsh attach-disk %s rbd:%s --target bus virtio --persistent
        """, dataImage, volume.getSizeGB(), vm.getId(), dataImage);

        volumeAgent.attach(
                util.copy(vm.getComputeServer(), Node.class),
                command,
                VolumeEvent.builder().volumeId(volume.getId()).action(1).build()
        );
    }

    public void detach(DetachVolumeRequest request) {
        Volume volume = this.volumeRepository
                .findById(request.getVolumeId())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy ổ cứng"));

        if (volume.getStatus() == VolumeStatus.AVAILABLE.getValue()) {
            throw new IllegalArgumentException("Ổ cứng chưa được sử dụng nên không thể tách ổ");
        }

        volume.setVirtualMachineId(null)
                .setStatus(VolumeStatus.DETACHING.getValue());
        this.volumeRepository.save(volume);

        VirtualMachineResponse vm = virtualMachineRepository
                .findOneById(request.getVmId())
                .orElseThrow(() -> new IllegalArgumentException("not found vm with id: " + request.getVmId()));

        String dataImage = "volume-pool/" + volume.getId();
        String command = String.format("""
            virsh detach-disk %s rbd:%s --target bus virtio --persistent
        """, dataImage, volume.getSizeGB(), vm.getId(), dataImage);
        volumeAgent.attach(
                util.copy(vm.getComputeServer(), Node.class),
                command,
                VolumeEvent.builder().volumeId(volume.getId()).action(2).build()
        );
    }


}