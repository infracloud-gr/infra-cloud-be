package site.viosmash.infra.service;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.context.ApplicationContext;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.viosmash.infra.dto.request.SnapshotCreateRequest;
import site.viosmash.infra.dto.request.SnapshotUpdateRequest;
import site.viosmash.infra.dto.response.SnapshotResponse;
import site.viosmash.infra.entity.Snapshot;
import site.viosmash.infra.entity.VirtualMachine;
import site.viosmash.infra.mq.event.SnapshotEvent;
import site.viosmash.infra.repository.SnapshotRepository;
import site.viosmash.infra.repository.VirtualMachineRepository;
import site.viosmash.infra.util.enums.Status;

@RequiredArgsConstructor
@Service
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class SnapshotService {

    SnapshotRepository snapshotRepository;

    VirtualMachineRepository virtualMachineRepository;

    ApplicationContext context;

    @Transactional
    public String create(SnapshotCreateRequest req) {
        VirtualMachine vm = virtualMachineRepository
                .findByIdAndStatus(req.getVmId(), Status.ACTIVE.getValue())
                .orElseThrow(() -> new IllegalArgumentException("not found vm with id: " + req.getVmId()));

        Snapshot snapshot = new Snapshot();
        snapshot.setName(req.getName());
        snapshot.setDescription(req.getDescription());
        snapshot.setVmId(req.getVmId());
        snapshot.setSize(vm.getRootDisk());
        snapshot.setStatus(Status.ACTIVE.getValue());

        this.snapshotRepository.save(snapshot);

        SnapshotEvent event = SnapshotEvent.builder()
                .snapshotId(snapshot.getId())
                .action(SnapshotEvent.SnapshotAction.CREATE)
                .fromImage(vm.getImage())
                .serverId(vm.getServerId())
                .build();
        context.publishEvent(event);
        return snapshot.getId();
    }

    public String update(String id, SnapshotUpdateRequest req) {
        Snapshot snapshot = this.snapshotRepository
                .findByIdAndStatus(id, Status.ACTIVE.getValue())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy snapshot với id: " + id));

        if (req.getName() != null && !req.getName().isEmpty()) {
            snapshot.setName(req.getName());
        }

        if (req.getDescription() != null && !req.getDescription().isEmpty()) {
            snapshot.setDescription(req.getDescription());
        }

        this.snapshotRepository.save(snapshot);
        return snapshot.getId();
    }

    public Page<SnapshotResponse> getList(Pageable pageable, String keyword, String vmId) {
        String userId = null;
        if (keyword != null) {
            keyword = "%" + keyword.toLowerCase() + "%";
        } else {
            keyword = "%%";
        }

        if (vmId != null && vmId.isEmpty()) {
            vmId = null;
        }

        return this.snapshotRepository.findAllByKeyword(pageable, userId, keyword, vmId);
    }

    @Transactional
    public void delete(String id) {
        Snapshot snapshot = this.snapshotRepository
                .findByIdAndStatus(id, Status.ACTIVE.getValue())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy snapshot với id: " + id));

        VirtualMachine vm = virtualMachineRepository
                .findByIdAndStatus(snapshot.getVmId(), Status.ACTIVE.getValue())
                .orElseThrow(() -> new IllegalArgumentException("not found vm with id: " + snapshot.getVmId()));

        if (vm.getSnapshotId() != null && vm.getSnapshotId().equals(id)) {
            throw new IllegalArgumentException("Không thể xóa snapshot trong khi máy ảo đang dùng");
        }

        snapshot.setStatus(Status.DELETED.getValue());
        this.snapshotRepository.save(snapshot);

        SnapshotEvent event = SnapshotEvent.builder()
                .fromImage(vm.getImage())
                .action(SnapshotEvent.SnapshotAction.DELETE)
                .snapshotId(snapshot.getId())
                .serverId(snapshot.getId())
                .build();
        context.publishEvent(event);
    }

    @Transactional
    public void revert(String id) {
        Snapshot snapshot = this.snapshotRepository
                .findByIdAndStatus(id, Status.ACTIVE.getValue())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy snapshot với id: " + id));

        VirtualMachine vm = virtualMachineRepository
                .findByIdAndStatus(snapshot.getVmId(), Status.ACTIVE.getValue())
                .orElseThrow(() -> new IllegalArgumentException("not found vm with id: " + snapshot.getVmId()));
        if (vm.getSnapshotId() != null && vm.getSnapshotId().equals(snapshot.getId())) {
            return;
        }
        vm.setSnapshotId(vm.getSnapshotId());
        this.virtualMachineRepository.save(vm);

        SnapshotEvent event = SnapshotEvent.builder()
                .fromImage(vm.getImage())
                .action(SnapshotEvent.SnapshotAction.REVERT)
                .snapshotId(snapshot.getId())
                .serverId(vm.getServerId())
                .build();
        context.publishEvent(event);
    }
}