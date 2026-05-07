package site.viosmash.infra.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import site.viosmash.infra.agent.SnapshotAgent;
import site.viosmash.infra.dto.request.SnapshotCreateRequest;
import site.viosmash.infra.dto.request.SnapshotUpdateRequest;
import site.viosmash.infra.dto.response.SnapshotResponse;
import site.viosmash.infra.entity.Snapshot;
import site.viosmash.infra.repository.SnapshotRepository;

@RequiredArgsConstructor
@Service
public class SnapshotService {

    private final SnapshotRepository snapshotRepository;

    private final SnapshotAgent snapshotAgent;

    public String create(SnapshotCreateRequest req) {

        int countSnapshot = this.snapshotRepository.countByVmId(req.getVmId());
        if(countSnapshot >= 2) {
            throw exception(400, "Chỉ có thể tạo tối đa 2 snapshot");
        }
        VirtualMachineDTO vm = virtualMachineApi.findById(req.getVmId());

        Snapshot snapshot = new Snapshot();
        snapshot.setName(req.getName());
        snapshot.setDescription(req.getDescription());
        snapshot.setVmId(req.getVmId());
        snapshot.setSize(vm.getRootDisk());
        this.snapshotRepository.save(snapshot);

        snapshotAgent.create(
                Util.copyObject(vm.getComputeServer(), Node.class),
                req.getVmId(),
                snapshot.getId(),
                req.getDescription()
        );

        return snapshot.getId();
    }

    public String update(String id, SnapshotUpdateRequest req) {
        Snapshot snapshot = this.snapshotRepository.findById(id).orElseThrow(() -> exception(404, "Không tìm thấy snapshot với id: " + id));

        if(req.getName() != null && !req.getName().isEmpty()) {
            snapshot.setName(req.getName());
        }

        if(req.getDescription() != null && !req.getDescription().isEmpty()) {
            snapshot.setDescription(req.getDescription());
        }

        this.snapshotRepository.save(snapshot);

        return snapshot.getId();
    }

    public Page<SnapshotResponse> getList(Pageable pageable, String keyword, String vmId) {
        String userId = null;
        if(keyword != null) {
            keyword = "%" + keyword.toLowerCase() + "%";
        } else {
            keyword = "%%";
        }

        if(vmId != null && vmId.isEmpty()) {
            vmId = null;
        }

        return this.snapshotRepository.findAllByKeyword(pageable, userId, keyword, vmId);
    }

    public void delete(String id) {
        Snapshot snapshot = this.snapshotRepository.findById(id).orElseThrow(() -> exception(404, "Không tìm thấy snapshot với id: " + id));
        VirtualMachineDTO vm = Exceptional.process(
                snapshot.getVmId(),
                (vmId) -> virtualMachineApi.findById(vmId),
                null
        );

        if(vm != null) {
            snapshotAgent.delete(
                    ObjectUtils.copy(vm.getComputeServer(), Node.class),
                    vm.getId(),
                    snapshot.getId()
            );
        }
        snapshotRepository.delete(snapshot);
    }

    public void revert(String id) {
        Snapshot snapshot = this.snapshotRepository.findById(id).orElseThrow(() -> exception(404, "Không tìm thấy snapshot với id: " + id));
        VirtualMachineDTO vm = Exceptional.process(
                snapshot.getVmId(),
                (vmId) -> virtualMachineApi.findById(vmId),
                null
        );

        if(vm != null) {
            snapshotAgent.revert(
                    Util.copyObject(vm.getComputeServer(), Node.class),
                    vm.getId(),
                    id
            );
        }
    }

    public void deleteAllByVmId(String id) {
        this.snapshotRepository.deleteAllByVmId(id);
    }
}