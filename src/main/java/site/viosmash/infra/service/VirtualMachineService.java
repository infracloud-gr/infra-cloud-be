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
import site.viosmash.infra.dto.request.VolumeCreatedRequest;
import site.viosmash.infra.dto.response.ServerResponse;
import site.viosmash.infra.dto.response.SubnetResponse;
import site.viosmash.infra.dto.response.VirtualMachineResponse;
import site.viosmash.infra.dto.response.VolumeResponse;
import site.viosmash.infra.entity.*;
import site.viosmash.infra.repository.*;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.RouterType;
import site.viosmash.infra.util.enums.Status;
import site.viosmash.infra.util.enums.VolumeType;

import java.io.IOException;
import java.util.Arrays;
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
                flavor.getRam()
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


        Volume volume = volumeService.create(new VolumeCreatedRequest()
                .setSizeGB(flavor.getRootDisk())
                .setType(VolumeType.ROOT_DISK.getValue())
                .setVmId(virtualMachine.getId())
                .setName("root disk - " + virtualMachine.getId()));
        virtualMachine.setVolumeId(volume.getId());

        /**
         * path of os cloud image
         */
        CloudImage cloudImage = cloudImageRepository
                .findById(req.getCloudImageId())
                .orElseThrow(() -> new IllegalArgumentException("not found cloud image with id: " + req.getCloudImageId()));

        virtualMachineAgent.createInstance(
                util.copy(computeServer, Node.class),
                new VirtualMachineInstanceCreateRequest()
                        .setMac(port.getMacAddress())
                        .setIp(port.getIp())
                        .setCloudImagePath(cloudImage.getFullPath())
                        .setGateway(subnet.getGatewayIp())
                        .setName(virtualMachine.getName())
                        .setPassword(virtualMachine.getPassword())
                        .setVlanId(subnet.getVlanId())
                        .setLibvirtNetwork(network.getLibvirtNetworkName())
                        .setRam(virtualMachine.getRam())
                        .setVCpu(virtualMachine.getVcpu())
                        .setDomainNameServers(subnet.getDnsNameServers())
                        .setId(virtualMachine.getId())
                        .setRootDisk(flavor.getRootDisk())
                        .setRootDiskPath(volume.getFullPath())
        );

        Router router = routerService.create(new RouterCreateRequest()
                .setType(RouterType.INTERNAL.getValue())
                .setNetworkId(subnet.getNetworkId())
                .setName("internal-router"));
        portService.createRouterPort(subnet.getId(), router.getId());

        virtualMachine.setStatus(Status.CREATING.getValue());
        this.virtualMachineRepository.save(virtualMachine);

        computeServer.setUsedCpu(computeServer.getUsedCpu() + flavor.getVcpu());
        computeServer.setUsedRam(computeServer.getUsedRam() + flavor.getRam());
        this.serverRepository.save(computeServer);
    }

    public void delete(String vmId) {
        VirtualMachineResponse virtualMachine = this.virtualMachineRepository
                .findOneById(vmId)
                .orElseThrow(() -> new IllegalArgumentException("not found vm with id: " + vmId));

        virtualMachineAgent.deleteInstance(
                util.copy(virtualMachine.getComputeServer(), Node.class),
                virtualMachine.getId()
        );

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

        virtualMachineAgent.shutdownInstance(
                util.copy(computeServer, Node.class),
                virtualMachine.getId()
        );

        virtualMachine.setStatus(Status.INACTIVE.getValue());
        this.virtualMachineRepository.save(virtualMachine);
    }

    public void turnOn(String id) {
        VirtualMachine virtualMachine = this.virtualMachineRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("not found vm with id: " + id));

        ServerResponse serverResponse = serverRepository
                .findOneByIdAndStatus(virtualMachine.getServerId(), Status.ACTIVE.getValue())
                .orElseThrow(() -> new IllegalArgumentException("not found server with id: " + virtualMachine.getServerId()));

        virtualMachineAgent.startInstance(
                util.copy(serverResponse, Node.class),
                virtualMachine.getId()
        );

        virtualMachine.setStatus(Status.ACTIVE.getValue());
        this.virtualMachineRepository.save(virtualMachine);
    }

    public VirtualMachineResponse getById(String vmId) {
        return this.virtualMachineRepository.findOneById(vmId).orElseThrow(() -> new IllegalArgumentException("not found vm with id: " + vmId));
    }

    public String console(String vmId) {
        VirtualMachineResponse vm = this.virtualMachineRepository.findOneById(vmId).orElseThrow(() -> new IllegalArgumentException("not found vm with id: " + vmId));
        String url = "http://";
        if (vm.getComputeServer().getDomain() != null && !vm.getComputeServer().getDomain().isEmpty()) {
            url += vm.getComputeServer().getDomain();
        } else {
            url += vm.getComputeServer().getIp();
        }

        url += ":6080/vnc.html?path=?token=" + vmId;
        return url;
    }

    @Transactional
    public void updateConfig(String vmId, String flavorId) throws IOException {
        Flavor flavor = this.flavorRepository
                .findById(flavorId)
                .orElseThrow(() -> new IllegalArgumentException("not found flavor with id: " + flavorId));
        VirtualMachine virtualMachine = virtualMachineRepository.findById(vmId)
                .orElseThrow(() -> new IllegalArgumentException("not found vm with id: " + vmId));

        if (virtualMachine.getRam().equals(flavor.getRam())
                && virtualMachine.getVcpu().equals(flavor.getVcpu())
                && virtualMachine.getRootDisk().equals(flavor.getRootDisk())) {
            throw new IllegalArgumentException("Config must be different");
        }

        if (flavor.getRootDisk() < virtualMachine.getRootDisk()) {
            throw new IllegalArgumentException("Disk shrinking is not supported");
        }


        Server server = serverRepository
                .findById(virtualMachine.getServerId())
                .orElseThrow(() -> new IllegalArgumentException("not found server with id: " + virtualMachine.getServerId()));

        int diffRam = flavor.getRam() - virtualMachine.getRam();
        int diffCpu = flavor.getVcpu() - virtualMachine.getVcpu();

        VolumeResponse volume = volumeService.checkResize(virtualMachine.getVolumeId(), flavor.getRootDisk());

        Server migrateServer = null;
        if (!(server.getRam() - server.getUsedRam() >= diffRam && server.getCpu() - server.getUsedRam() >= diffCpu)) {
            migrateServer = serverRepository.findBestComputeServer(
                    flavor.getVcpu(),
                    flavor.getRam()
            );

            if (migrateServer == null) {
                throw new IllegalArgumentException("Cập nhật thất bại, không tìm thấy máy chủ phù hợp");
            }
        }

        if (migrateServer == null) {
            // storage server doesn't enough
            if (volume.getStorageServer() != null) {
                virtualMachineAgent.updateConfig(
                        util.copy(server, Node.class),
                        VirtualMachineService.class.getResourceAsStream("/scripts/update-config-2.sh"),
                        virtualMachine.getId(),
                        flavor.getVcpu(),
                        flavor.getRam(),
                        flavor.getRootDisk(),
                        volume.getFullMountPath()
                );
                volumeService.updateSize(volume.getId(), flavor.getRootDisk(), volume.getStorageServer().getId());
            } else {
                //update config1
                virtualMachineAgent.updateConfig(
                        util.copy(server, Node.class),
                        VirtualMachineService.class.getResourceAsStream("/scripts/update-config-1.sh"),
                        virtualMachine.getId(),
                        flavor.getVcpu(),
                        flavor.getRam(),
                        flavor.getRootDisk()
                );
                volumeService.updateSize(volume.getId(), flavor.getRootDisk(), null);
            }
            server.setUsedRam(server.getUsedRam() + diffRam);
            server.setUsedCpu(server.getUsedCpu() + diffCpu);
        } else {
            if (volume.getStorageServer() != null) {
                //update config1
                virtualMachineAgent.updateConfig(
                        util.copy(server, Node.class),
                        VirtualMachineService.class.getResourceAsStream("/scripts/update-config-3.sh"),
                        virtualMachine.getId(),
                        flavor.getVcpu(),
                        flavor.getRam(),
                        flavor.getRootDisk()
                );
            } else {
                //update config1
                virtualMachineAgent.updateConfig(
                        util.copy(server, Node.class),
                        VirtualMachineService.class.getResourceAsStream("/scripts/update-config-3.sh"),
                        virtualMachine.getId(),
                        flavor.getVcpu(),
                        flavor.getRam(),
                        flavor.getRootDisk(),
                        migrateServer.getIp()
                );
                volumeService.updateSize(volume.getId(), flavor.getRootDisk(), null);
            }
            server.setUsedRam(server.getUsedRam() - virtualMachine.getRam());
            server.setUsedCpu(server.getUsedCpu() - virtualMachine.getVcpu());
            migrateServer.setUsedCpu(flavor.getVcpu());
            migrateServer.setUsedRam(Float.valueOf(flavor.getRam()));
            virtualMachine.setServerId(migrateServer.getId());
        }

        virtualMachine.setRam(flavor.getRam());
        virtualMachine.setVcpu(flavor.getVcpu());
        virtualMachine.setRootDisk(flavor.getRootDisk());
        virtualMachineRepository.save(virtualMachine);
        serverRepository.save(server);
        if (migrateServer != null) serverRepository.save(migrateServer);
    }

    public void validate(String vmId) {
        String userId = null;
        util.validateVM(vmId, userId);
    }
}