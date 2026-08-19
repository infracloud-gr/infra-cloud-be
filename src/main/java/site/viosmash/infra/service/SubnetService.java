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
import site.viosmash.infra.util.aspect.log.LogActivity;
import site.viosmash.infra.util.enums.Action;
import site.viosmash.infra.util.enums.Module;

@Service
@RequiredArgsConstructor
public class SubnetService {

    private final SubnetRepository subnetRepository;

    @LogActivity(action = Action.CREATE, module = Module.NETWORK, description = "Tạo phân mạng ảo #{#req.name}")
    public Subnet create(SubnetCreateRequest req) {
        String subnetHost = req.getCidr().split("/")[0];
        boolean exists = this.subnetRepository
                .findByNetworkId(req.getNetworkId())
                .stream()
                .anyMatch(r -> r.getCidr().startsWith(subnetHost + "/"));
        if (exists) {
            throw new IllegalArgumentException("Subnet host đã tồn tại trong network này.");
        }

        Subnet subnet = new Subnet().setName(req.getName())
                .setCidr(req.getCidr())
                .setEndIp(req.getEndIp()).setGatewayIp(req.getGatewayIp())
                .setNetworkId(req.getNetworkId()).setDnsNameServers(req.getDnsNameServers())
                .setStartIp(req.getStartIp());

        this.subnetRepository.save(subnet);
        return subnet;
    }

    @LogActivity(action = Action.UPDATE, module = Module.NETWORK, description = "Cập nhật phân mạng ảo #{#result.name}")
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

    @LogActivity(action = Action.DELETE, module = Module.NETWORK, description = "Xóa phân mạng ảo #{#subnetId}")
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