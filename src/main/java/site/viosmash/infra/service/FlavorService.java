package site.viosmash.infra.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import site.viosmash.infra.dto.request.FlavorCreateRequest;
import site.viosmash.infra.dto.request.FlavorUpdateRequest;
import site.viosmash.infra.dto.response.FlavorResponse;
import site.viosmash.infra.entity.Flavor;
import site.viosmash.infra.repository.FlavorRepository;

@Service
@RequiredArgsConstructor
public class FlavorService {

    private final FlavorRepository flavorRepository;

    public void create(FlavorCreateRequest req) {

        Flavor flavor = Exceptional.process(req, info -> {
            return findByRamAndCpuAndDisk(info.getRam(), info.getVcpu(), info.getRootDisk());
        }, null);

        if(flavor != null) {
            throw exception(500, String.format("""
                    Exists flavor: (ram, vcpu, disk) = (%d, %d, %d)
                    """, req.getRam(), req.getVcpu(), req.getRootDisk()));
        }

        flavor = new Flavor()
                .setName(req.getName())
                .setRam(req.getRam())
                .setRootDisk(req.getRootDisk())
                .setVcpu(req.getVcpu());

        this.flavorRepository.save(flavor);
        return flavor;
    }

    public void update(String id, FlavorUpdateRequest req) {
        Flavor flavor = this.flavorRepository.findById(id).orElseThrow(() -> exception(404, "not found flavor id: " + id));

        if(req.getName() != null && !req.getName().isEmpty()) {
            flavor.setName(req.getName());
        }
        if(req.getVcpu() != null) {
            flavor.setVcpu(req.getVcpu());
        }
        if(req.getRam() != null) {
            flavor.setRam(req.getRam());
        }
        if(req.getRootDisk() != null) {
            flavor.setRootDisk(req.getRootDisk());
        }

        this.flavorRepository.save(flavor);
        return flavor;
    }

    public Page<FlavorResponse> getList(Pageable pageable, String keyword) {
        if(keyword != null) {
            keyword = "%" + keyword + "%";
        } else {
            keyword = "%%";
        }
        return flavorRepository.findAllByKeyword(pageable, keyword);
    }

    public Flavor findByRamAndCpuAndDisk(int ram, int cpu, int disk) {
        Flavor flavor = this.flavorRepository
                .findByRamAndVcpuAndRootDisk(ram, cpu, disk)
                .orElseThrow(() -> exception(400, String.format("""
                        Not found flavor: (ram, vCpu, disk) = (%d, %d, %d)
                        """, ram, cpu, disk)));
        return flavor;
    }

    public FlavorResponse getById(String id) {
        return this.flavorRepository.findOneById(id);
    }

    public void delete(String id) {
        this.flavorRepository.deleteById(id);
    }
}