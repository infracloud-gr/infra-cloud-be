package site.viosmash.infra.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import site.viosmash.infra.dto.request.SubnetCreateRequest;
import site.viosmash.infra.dto.request.SubnetUpdateRequest;
import site.viosmash.infra.dto.response.SubnetResponse;
import site.viosmash.infra.entity.Subnet;
import site.viosmash.infra.repository.SubnetRepository;

@Service
@RequiredArgsConstructor
public class SubnetService {

    private final SubnetRepository subnetRepository;

    public Subnet create(SubnetCreateRequest req) {
        Subnet s = this.subnetRepository
                .findByNetworkIdAndVlanId(req.getVlanId(), req.getNetworkId())
                .filter(r -> !r.getCidr().trim().equals(req.getCidr().trim()))
                .orElse(null);
        if (s != null) {
            throw new IllegalArgumentException("VlanId hoặc Cidr đã tồn tại trong network này.");
        }

        Subnet subnet = new Subnet().setName(req.getName())
                .setCidr(req.getCidr()).setVlanId(req.getVlanId())
                .setEndIp(req.getEndIp()).setGatewayIp(req.getGatewayIp())
                .setNetworkId(req.getNetworkId()).setDnsNameServers(req.getDnsNameServers())
                .setStartIp(req.getStartIp());

        this.subnetRepository.save(subnet);
        return subnet;
    }

    public Subnet update(String id, SubnetUpdateRequest req) {
        Subnet subnet = this.subnetRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("not found subnet"));
        if (req.getName() != null && !req.getName().isEmpty()) {
            subnet.setName(req.getName());
        }
        this.subnetRepository.save(subnet);
        return subnet;
    }

    public SubnetResponse getById(String id) {
        return subnetRepository.findOneById(id);
    }

    public void delete(String subnetId) {
        this.subnetRepository.deleteById(subnetId);
    }

    public Page<SubnetResponse> getList(Pageable pageable, String networkId, String keyword) {
        if (keyword != null) {
            keyword = "%" + keyword + "%";
        } else {
            keyword = "%%";
        }

        if (networkId != null && networkId.isEmpty()) {
            networkId = null;
        }
        return subnetRepository.findAllByKeyword(networkId, keyword, pageable);
    }
}