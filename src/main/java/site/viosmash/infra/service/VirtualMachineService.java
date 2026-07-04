package site.viosmash.infra.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.viosmash.infra.agent.Node;
import site.viosmash.infra.agent.VirtualMachineAgent;
import site.viosmash.infra.dto.request.RouterCreateRequest;
import site.viosmash.infra.dto.request.VirtualMachineCreateRequest;
import site.viosmash.infra.dto.request.VirtualMachineInstanceCreateRequest;
import site.viosmash.infra.dto.response.ServerResponse;
import site.viosmash.infra.dto.response.SubnetResponse;
import site.viosmash.infra.dto.response.VirtualMachineResponse;
import site.viosmash.infra.entity.*;
import site.viosmash.infra.repository.*;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.Constant;
import site.viosmash.infra.util.enums.DeviceType;
import site.viosmash.infra.util.enums.RouterType;
import site.viosmash.infra.util.enums.Status;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class VirtualMachineService {

    private final VirtualMachineRepository virtualMachineRepository;

    private final FlavorRepository flavorRepository;

    private final ServerRepository serverRepository;

    private final SSHKeyRepository sshKeyRepository;

    private final SubnetRepository subnetRepository;

    private final PortService portService;

    private final VirtualMachineAgent virtualMachineAgent;

    private final VolumeService volumeService;

    private final CloudImageRepository cloudImageRepository;

    private final NetworkRepository networkRepository;

    private final RouterService routerService;

    private final Util util;

    @Transactional
    public void create(VirtualMachineCreateRequest req) {
        Flavor flavor = flavorRepository.findById(req.getFlavorId())
                .orElseThrow(() -> new IllegalArgumentException("not found flavor: " + req.getFlavorId()));

        Server computeServer = serverRepository.findBestComputeServer(
                flavor.getVcpu(),
                flavor.getRam(),
                flavor.getRootDisk()
        );

        if (computeServer == null) {
            throw new IllegalArgumentException("Không tìm thấy máy chủ phù hợp để tạo máy ảo");
        }

        VirtualMachine virtualMachine = new VirtualMachine()
                .setName(Arrays.stream(Optional.of(req.getName()).orElse(UUID.randomUUID().toString()).split("\\s+")).collect(Collectors.joining("-")))
                .setSubnetId(req.getSubnetId())
                .setRam(flavor.getRam())
                .setRootDisk(flavor.getRootDisk())
                .setServerId(computeServer.getId())
                .setPassword((req.getPassword() == null || req.getPassword().isEmpty()) ? UUID.randomUUID().toString().substring(0, 8) : req.getPassword())
                .setVcpu(flavor.getVcpu());


        SSHKey sshKey = sshKeyRepository.findById(req.getSshKeyId()).orElse(null);
        if (sshKey != null) {
            virtualMachine.setSshPrivateKey(sshKey.getPrivateKey());
            virtualMachine.setSshPublicKey(sshKey.getPublicKey());
        }

        /**
         * create a port and allocate ip to virtual machine
         */

        SubnetResponse subnet = subnetRepository.findOneById(req.getSubnetId());
        Network network = networkRepository.findById(subnet.getNetworkId())
                .orElseThrow(() -> new IllegalArgumentException("not found network with id: " + subnet.getNetworkId()));

        Port port = portService.createVMPort(subnet.getId(), virtualMachine.getId());
        virtualMachine.setIp(port.getIp());

        /**
         * path of os cloud image
         */
        CloudImage cloudImage = cloudImageRepository
                .findById(req.getCloudImageId())
                .orElseThrow(() -> new IllegalArgumentException("not found cloud image with id: " + req.getCloudImageId()));
        virtualMachine.setCloudImageId(cloudImage.getId());

        virtualMachineAgent.createInstance(
                util.copy(computeServer, Node.class),
                new VirtualMachineInstanceCreateRequest()
                        .setMac(port.getMacAddress())
                        .setIp(port.getIp())
                        .setCloudImagePath(Constant.CLOUD_IMAGE_FOLDER + cloudImage.getName())
                        .setGateway(subnet.getGatewayIp())
                        .setName(virtualMachine.getName())
                        .setPassword(virtualMachine.getPassword())
                        .setVlanId(subnet.getVlanId())
                        .setLibvirtNetwork(network.getLibvirtNetworkName())
                        .setRam(virtualMachine.getRam())
                        .setVCpu(virtualMachine.getVcpu())
                        .setDomainNameServers(subnet.getDnsNameServers())
                        .setId(virtualMachine.getId())
                        .setOsVariant(cloudImage.getVariant())
                        .setOs(cloudImage.getOs())
                        .setRootDisk(flavor.getRootDisk())
                        .setCidr(subnet.getCidr())
                        .setTemplate(cloudImage.getTemplate())
        );

        Router router = routerService.create(new RouterCreateRequest()
                .setType(RouterType.INTERNAL.getValue())
                .setNetworkId(subnet.getNetworkId())
                .setName("internal-router"));
        portService.createRouterPort(subnet.getId(), router.getId());

        String code = "VM_" + UUID.randomUUID().toString().substring(0, 8);
        while(virtualMachineRepository.findByCode(code).isPresent()) {
            code = UUID.randomUUID().toString().substring(0, 8);
        }
        virtualMachine.setCode(code);
        virtualMachine.setStatus(Status.CREATING.getValue());
        this.virtualMachineRepository.save(virtualMachine);

        computeServer.setUsedCpu(computeServer.getUsedCpu() + flavor.getVcpu());
        computeServer.setUsedRam(computeServer.getUsedRam() + flavor.getRam());
        this.serverRepository.save(computeServer);
    }

    @Transactional
    public void delete(String vmId) {
        VirtualMachine virtualMachine = this.virtualMachineRepository
                .findById(vmId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy máy ảo với id: " + vmId));

        portService.getPortRepository().deleteAllByDeviceIdAndDeviceType(vmId, DeviceType.VM_INSTANCE.getValue());

        Server server = serverRepository
                .findById(virtualMachine.getServerId(), Status.ACTIVE.getValue())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy máy chủ ảo hóa"));
        server.setUsedRam(server.getUsedRam() - virtualMachine.getRam());
        server.setUsedCpu(server.getUsedCpu() - virtualMachine.getVcpu());
        server.setUsedDisk(server.getUsedDisk() - virtualMachine.getRootDisk());
        serverRepository.save(server);

        List<Volume> volumes = volumeService.getVolumeRepository().findAllByKeyword(null, vmId);
        for (Volume volume : volumes) {
            volumeService.delete(volume.getId(), true);
        }

        virtualMachineAgent.deleteInstance(util.copy(server, Node.class), vmId);
        volumeService.getVolumeAgent().delete(util.copy(server, Node.class), virtualMachine.getImage());
        this.virtualMachineRepository.deleteById(vmId);
    }

    public Page<VirtualMachineResponse> getList(Pageable pageable, String keyword, Integer status) {
        String userId = null;

        if (keyword != null) {
            keyword = "%" + keyword.toLowerCase() + "%";
        } else {
            keyword = "%%";
        }

        return virtualMachineRepository.findAllByKeyword(pageable, keyword, status, userId);
    }

    public void turnOff(String id) {
        VirtualMachine virtualMachine = this.virtualMachineRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("not found vm with id: " + id));

        ServerResponse computeServer = serverRepository
                .findOneByIdAndStatus(virtualMachine.getServerId(), Status.ACTIVE.getValue())
                .orElseThrow(() -> new IllegalArgumentException("not found server with id: " + virtualMachine.getServerId()));

        virtualMachineAgent.shutdownInstance(util.copy(computeServer, Node.class), virtualMachine.getId());

        virtualMachine.setStatus(Status.INACTIVE.getValue());
        this.virtualMachineRepository.save(virtualMachine);
    }

    public void turnOn(String id) {
        VirtualMachine virtualMachine = this.virtualMachineRepository
                .findById(id)
                .orElseThrow(() -> new IllegalArgumentException("not found vm with id: " + id));

        ServerResponse serverResponse = serverRepository
                .findOneByIdAndStatus(virtualMachine.getServerId(), Status.ACTIVE.getValue())
                .orElseThrow(() -> new IllegalArgumentException("not found server with id: " + virtualMachine.getServerId()));

        virtualMachineAgent.startInstance(util.copy(serverResponse, Node.class), virtualMachine.getId());

        virtualMachine.setStatus(Status.ACTIVE.getValue());
        this.virtualMachineRepository.save(virtualMachine);
    }

    public VirtualMachineResponse getById(String vmId) {
        return this.virtualMachineRepository
                .findOneById(vmId)
                .orElseThrow(() -> new IllegalArgumentException("not found vm with id: " + vmId));
    }

    @Transactional
    public void updateConfig(String vmId, String flavorId) throws IOException {
        Flavor flavor = this.flavorRepository
                .findById(flavorId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy cấu hình: " + flavorId));

        VirtualMachine virtualMachine = virtualMachineRepository
                .findById(vmId)
                .filter(r -> r.getStatus() == Status.ACTIVE.getValue())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy máy ảo" + vmId));

        if (virtualMachine.getRam().equals(flavor.getRam())
                && virtualMachine.getVcpu().equals(flavor.getVcpu())
                && virtualMachine.getRootDisk().equals(flavor.getRootDisk())) {
            throw new IllegalArgumentException("Cấu hình phải khác với cấu hình ban đầu");
        }

        if (flavor.getRootDisk() < virtualMachine.getRootDisk()) {
            throw new IllegalArgumentException("Cấu hình ổ cứng không được nhỏ hơn cấu hình trước đó");
        }

        Server server = serverRepository
                .findById(virtualMachine.getServerId())
                .filter(r -> r.getStatus() == Status.ACTIVE.getValue())
                .orElse(null);

        if (server == null
                || server.getCpuRemaining() < flavor.getVcpu()
                || server.getDiskRemaining() < flavor.getRootDisk()
                || server.getRamRemaining() < flavor.getRam()) {
            Server newServer = serverRepository.findBestComputeServer(flavor.getVcpu(), flavor.getRam(), flavor.getRootDisk());
            if (newServer == null) {
                log.error("[updateConfig]Not found compute server meet the requirement for config: {}", flavor);
                throw new IllegalArgumentException("Đang có lỗi tại server, vui lòng liên hệ quản trị viên để được hỗ trợ");
            }

            // 1. if server is null => create new vm inside new server
            // 2. else migrate to new server

        } else {
            // update config to current server
        }

        // resize rbd image
    }
}