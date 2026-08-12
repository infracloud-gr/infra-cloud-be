package site.viosmash.infra.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.viosmash.infra.agent.Node;
import site.viosmash.infra.agent.SnapshotAgent;
import site.viosmash.infra.dto.request.SnapshotCreateRequest;
import site.viosmash.infra.dto.request.SnapshotUpdateRequest;
import site.viosmash.infra.dto.response.SnapshotResponse;
import site.viosmash.infra.dto.response.VirtualMachineResponse;
import site.viosmash.infra.entity.Snapshot;
import site.viosmash.infra.repository.SnapshotRepository;
import site.viosmash.infra.repository.VirtualMachineRepository;
import site.viosmash.infra.util.Util;

@RequiredArgsConstructor
@Service
public class SnapshotService {

    private final SnapshotRepository snapshotRepository;

    private final SnapshotAgent snapshotAgent;

    private final VirtualMachineRepository virtualMachineRepository;

    private final Util util;

    @Transactional
    public String create(SnapshotCreateRequest req) {

        int countSnapshot = this.snapshotRepository.countByVmId(req.getVmId());
        if (countSnapshot >= 2) {
            throw new IllegalArgumentException("Chỉ có thể tạo tối đa 2 snapshot");
        }

        VirtualMachineResponse vm = virtualMachineRepository
                .findOneById(req.getVmId())
                .orElseThrow(() -> new IllegalArgumentException("not found vm with id: " + req.getVmId()));

        String snapshotId = this.snapshotRepository.findLatestByVmId(req.getVmId());

        Snapshot snapshot = new Snapshot();
        snapshot.setName(req.getName());
        snapshot.setDescription(req.getDescription());
        snapshot.setVmId(req.getVmId());
        snapshot.setSize(vm.getRootDisk());
        snapshot.setParentId(snapshotId);

        this.snapshotRepository.save(snapshot);

        snapshotAgent.create(util.copy(vm.getComputeServer(), Node.class), vm.getImage(), snapshot.getId());
        return snapshot.getId();
    }

    public String update(String id, SnapshotUpdateRequest req) {
        Snapshot snapshot = this.snapshotRepository
                .findById(id)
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

    public void delete(String id) {
        Object childSnap = this.snapshotRepository.findByParentId(id);
        if (childSnap != null) {
            throw new IllegalArgumentException("");
        }

        Snapshot snapshot = this.snapshotRepository
                .findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy snapshot với id: " + id));

        VirtualMachineResponse vm = virtualMachineRepository
                .findOneById(snapshot.getVmId())
                .orElseThrow(() -> new IllegalArgumentException("not found vm with id: " + snapshot.getVmId()));

        snapshotAgent.delete(util.copy(vm.getComputeServer(), Node.class), vm.getImage(), snapshot.getId());
        snapshotRepository.delete(snapshot);
    }

    public void revert(String id) {
        Snapshot snapshot = this.snapshotRepository
                .findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy snapshot với id: " + id));

        VirtualMachineResponse vm = virtualMachineRepository
                .findOneById(snapshot.getVmId())
                .orElseThrow(() -> new IllegalArgumentException("not found vm with id: " + snapshot.getVmId()));

        snapshotAgent.delete(util.copy(vm.getComputeServer(), Node.class), vm.getImage(), snapshot.getId());
    }
}