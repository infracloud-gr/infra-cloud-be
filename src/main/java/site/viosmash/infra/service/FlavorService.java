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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class FlavorService {

    private final FlavorRepository flavorRepository;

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
                .setVcpu(req.getVcpu())
                .setBillingType(req.getBillingType())
                .setPrice(req.getPrice());
        flavor.setStatus(1);

        this.flavorRepository.save(flavor);
    }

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

        if (req.getBillingType() != null) {
            flavor.setBillingType(req.getBillingType());
        }

        if (req.getPrice() != null) {
            flavor.setPrice(req.getPrice());
        }

        this.flavorRepository.save(flavor);
    }

    public Page<FlavorResponse> getList(Pageable pageable, String keyword, Integer billingType) {
        if (keyword != null) {
            keyword = "%" + keyword + "%";
        } else {
            keyword = "%%";
        }

        return flavorRepository.findAllByKeyword(pageable, keyword, billingType);
    }

    public Map<String, List<Flavor>> aggregate() {
        List<Flavor> flavors = this.flavorRepository.findAll();
        Map<String, List<Flavor>> mapBillingType = new HashMap<>();
        for (Flavor flavor : flavors) {
            String key = flavor.getBillingType() + "";
            if (!mapBillingType.containsKey(key)) {
                mapBillingType.put(key, new ArrayList<>());
            }
            mapBillingType.get(key).add(flavor);
        }

        return mapBillingType;
    }

    public FlavorResponse getById(String id) {
        return this.flavorRepository.findOneById(id);
    }

    public void delete(String id) {
        this.flavorRepository.deleteById(id);
    }
}