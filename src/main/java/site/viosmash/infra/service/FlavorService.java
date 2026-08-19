package site.viosmash.infra.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.viosmash.infra.dto.request.FlavorCreateRequest;
import site.viosmash.infra.dto.request.FlavorUpdateRequest;
import site.viosmash.infra.dto.response.FlavorResponse;
import site.viosmash.infra.entity.Flavor;
import site.viosmash.infra.repository.FlavorRepository;
import site.viosmash.infra.util.aspect.log.LogActivity;
import site.viosmash.infra.util.enums.Action;
import site.viosmash.infra.util.enums.Module;

@Service
@RequiredArgsConstructor
public class FlavorService {

    private final FlavorRepository flavorRepository;

    @Transactional
    @LogActivity(action = Action.CREATE, module = Module.FLAVOR, description = "Tạo mới cấu hình máy ảo (Flavor)")
    public void create(FlavorCreateRequest req) {

        Flavor flavor = this.flavorRepository
                .findByRamAndVcpuAndRootDisk(req.getRam(), req.getVcpu(), req.getRootDisk())
                .orElse(null);

        if (flavor != null) {
            throw new IllegalArgumentException(String.format("""
                    Exists flavor: (ram, vcpu, disk) = (%d, %d, %d)
                    """, req.getRam(), req.getVcpu(), req.getRootDisk()));
        }

        flavor = new Flavor()
                .setName(req.getName())
                .setRam(req.getRam())
                .setRootDisk(req.getRootDisk())
                .setVcpu(req.getVcpu());
        flavor.setStatus(1);

        this.flavorRepository.save(flavor);
    }

    @Transactional
    @LogActivity(action = Action.UPDATE, module = Module.FLAVOR, description = "Cập nhật cấu hình máy ảo (Flavor)")
    public void update(String id, FlavorUpdateRequest req) {
        Flavor flavor = this.flavorRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("not found flavor id: " + id));

        if (req.getName() != null && !req.getName().isEmpty()) {
            flavor.setName(req.getName());
        }
        if (req.getVcpu() != null) {
            flavor.setVcpu(req.getVcpu());
        }
        if (req.getRam() != null) {
            flavor.setRam(req.getRam());
        }
        if (req.getRootDisk() != null) {
            flavor.setRootDisk(req.getRootDisk());
        }

        this.flavorRepository.save(flavor);
    }

    public Page<FlavorResponse> getList(Pageable pageable, String keyword) {
        if (keyword != null) {
            keyword = "%" + keyword + "%";
        } else {
            keyword = "%%";
        }
        return flavorRepository.findAllByKeyword(pageable, keyword);
    }

    public FlavorResponse getById(String id) {
        return this.flavorRepository.findOneById(id);
    }

    @Transactional
    @LogActivity(action = Action.DELETE, module = Module.FLAVOR, description = "Xóa cấu hình máy ảo (Flavor)")
    public void delete(String id) {
        this.flavorRepository.deleteById(id);
    }
}