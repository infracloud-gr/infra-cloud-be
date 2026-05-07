package site.viosmash.infra.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.viosmash.infra.agent.VirtualMachineAgent;
import site.viosmash.infra.repository.FlavorRepository;
import site.viosmash.infra.repository.SSHKeyRepository;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class VirtualMachineService {

    private final VirtualMachineRepository virtualMachineRepository;

    private final FlavorRepository flavorRepository;

    private final ComputeServerRepository computeServerRepository;

    private final SSHKeyRepository sshKeyRepository;

    private final SubnetApi subnetApi;

    private final PortApi portApi;

    private final VirtualMachineAgent virtualMachineAgent;

    private final VolumeApi volumeApi;

    private final CloudImageApi cloudImageApi;

    private final NetworkApi networkApi;

    private final RouterApi routerApi;

    @Transactional(rollbackFor = ServiceException.class)
    public VirtualMachine create(VirtualMachineCreateReqVO req) {
        List<RollbackExecution<String>> rollbackExecutions = new ArrayList<>();
        try {
            Flavor flavor = flavorRepository.findById(req.getFlavorId())
                    .orElseThrow(() -> exception(404, "not found flavor: " + req.getFlavorId()));
            ComputeServer computeServer = computeServerRepository.findBestComputeServer(
                    flavor.getVcpu(),
                    flavor.getRam()
            );

            if(computeServer == null) {
                throw exception(404, "Không tìm thấy máy chủ phù hợp để tạo máy ảo");
            }
            VirtualMachine virtualMachine = new VirtualMachine()
                    .setName(req.getName())
                    .setSubnetId(req.getSubnetId())
                    .setRam(flavor.getRam())
                    .setRootDisk(flavor.getRootDisk())
                    .setComputeServerId(computeServer.getId())
                    .setPassword((req.getPassword() == null || req.getPassword().isEmpty()) ? UUID.randomUUID().toString().substring(0, 8) : req.getPassword())
                    .setVCpu(flavor.getVcpu());


            SSHKey sshKey = sshKeyRepository.findById(req.getSshKeyId()).orElse(null);
            if (sshKey != null) {
                virtualMachine.setSshPrivateKey(sshKey.getPrivateKey());
            }

            /**
             * create a port and allocate ip to virtual machine
             */

            SubnetDTO subnet = subnetApi.getById(req.getSubnetId());
            NetworkDTO networkDTO = networkApi.checkNetwork(subnet.getNetworkId());

            PortDTO port = portApi.createPort(new PortReqVO()
                    .setDeviceId(virtualMachine.getId())
                    .setSubnetId(subnet.getId())
                    .setDeviceType(DeviceEnum.VM_INSTANCE));
            rollbackExecutions.add(new RollbackExecution<>(port.getId(), (id) -> portApi.deleteById(id)));
            virtualMachine.setIp(port.getIp());

            /**
             * volume will attach
             */
            VolumeDTO volume = volumeApi.createVolume(new VolumeCreateReqVO()
                    .setSizeGB(flavor.getRootDisk())
                    .setVmId(virtualMachine.getId())
                    .setName("root disk - " + virtualMachine.getId()));
            rollbackExecutions.add(new RollbackExecution<>(volume.getId(), (id) -> volumeApi.deleteById(id, true)));
            virtualMachine.setVolumeId(volume.getId());

            /**
             * path of os cloud image
             */
            CloudImageDTO cloudImage = cloudImageApi.getById(req.getCloudImageId());

            /**
             * test
             */
            virtualMachineAgent.createInstance(
                    ObjectUtils.copy(computeServer, Node.class),
                    new VirtualMachineInstanceCreateRequest()
                            .setMac(port.getMacAddress())
                            .setIp(port.getIp())
                            .setCloudImagePath(cloudImage.getRemoteAbsolutePath())
                            .setGateway(subnet.getGatewayIp())
                            .setName(virtualMachine.getName())
                            .setPassword(virtualMachine.getPassword())
                            .setVlanId(subnet.getVlanId())
                            .setLibvirtNetwork(networkDTO.getLibvirtNetworkName())
                            .setRam(virtualMachine.getRam())
                            .setVCpu(virtualMachine.getVCpu())
                            .setDomainNameServers(subnet.getDnsNameServers())
                            .setId(virtualMachine.getId())
                            .setRootDisk(flavor.getRootDisk())
                            .setStorageServerId(volume.getStorageServer().getId())
                            .setRootDiskPath(volume.getMountPath()),
                    () -> {
                        virtualMachineRepository.updateStatus(virtualMachine.getId(), Status.ACTIVE.getValue());
                    }
            );
            createInternalRouterAndPortIfNotExist(subnet, rollbackExecutions);

            this.virtualMachineRepository.save(virtualMachine);

            computeServer.setUsedCpu(computeServer.getUsedCpu() + flavor.getVcpu());
            computeServer.setUsedRam(computeServer.getUsedRam() + flavor.getRam());
            this.computeServerRepository.save(computeServer);
            return virtualMachine;
        } catch (Exception ex) {
            ex.printStackTrace();
            log.error("[error][VirtualMachineService][createVirtualMachine]({})", req);
            rollbackExecutions.forEach(RollbackExecution::executeRollback);
            throw exception(500, ex.getMessage());
        }

    }


    public void createInternalRouterAndPortIfNotExist(SubnetDTO subnet,
                                                      List<RollbackExecution<String>> rollbackExecutions) {
        RouterDTO router = routerApi.createRouter(
                "internal-router",
                RouterType.INTERNAL,
                subnet.getNetworkId());
        rollbackExecutions.add(new RollbackExecution<>(router.getId(), (id) -> routerApi.deleteById(id)));

        PortDTO port = portApi.createPort(
                new PortReqVO()
                        .setDeviceType(DeviceEnum.ROUTER)
                        .setDeviceId(router.getId())
                        .setSubnetId(subnet.getId()));
        rollbackExecutions.add(new RollbackExecution<>(port.getId(), (id) -> portApi.deleteById(id)));
    }

    @Override
    public void delete(String vmId) {
        VirtualMachine virtualMachine = this.virtualMachineRepository.findById(vmId)
                .orElseThrow(() -> new ServiceException(404, "not found vm"));

        ComputeServerRespVO computeServer = computeServerRepository.findOneById(virtualMachine.getComputeServerId());

        virtualMachineAgent.deleteInstance(
                ObjectUtils.copy(computeServer, Node.class),
                virtualMachine.getId()
        );

        this.virtualMachineRepository.delete(virtualMachine);
    }

    @Override
    public Page<VirtualMachineRespVO> getList(Pageable pageable, String keyword, Integer status) {
        String userId = null;

        if (keyword != null) {
            keyword = "%" + keyword.toLowerCase() + "%";
        } else {
            keyword = "%%";
        }

        return virtualMachineRepository.findAllByKeyword(pageable, keyword, status, userId);
    }

    @Override
    public void turnOff(String id) {
        VirtualMachine virtualMachine = this.virtualMachineRepository.findById(id)
                .orElseThrow(() -> new ServiceException(404, "not found vm"));
        ComputeServerRespVO computeServer = computeServerRepository.findOneById(virtualMachine.getComputeServerId());

        virtualMachineAgent.shutdownInstance(
                ObjectUtils.copy(computeServer, Node.class),
                virtualMachine.getId()
        );

        virtualMachine.setStatus(VirtualMachineStatus.SHUTDOWN.getValue());
        this.virtualMachineRepository.save(virtualMachine);
    }

    @Override
    public void turnOn(String id) {
        VirtualMachine virtualMachine = this.virtualMachineRepository.findById(id)
                .orElseThrow(() -> new ServiceException(404, "not found vm"));
        ComputeServerRespVO computeServer = computeServerRepository.findOneById(virtualMachine.getComputeServerId());

        virtualMachineAgent.startInstance(
                ObjectUtils.copy(computeServer, Node.class),
                virtualMachine.getId()
        );

        virtualMachine.setStatus(VirtualMachineStatus.RUNNING.getValue());
        this.virtualMachineRepository.save(virtualMachine);
    }

    @Override
    public VirtualMachineRespVO getById(String vmId) {
        return this.virtualMachineRepository.findOneById(vmId);
    }

    @Override
    public String console(String vmId) {
        VirtualMachineRespVO vm = this.virtualMachineRepository.findOneById(vmId);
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
        Flavor flavor = this.flavorRepository.findById(flavorId).orElseThrow(() -> exception(404, "not found flavor"));
        VirtualMachine virtualMachine = virtualMachineRepository.findById(vmId)
                .orElseThrow(() -> exception(404, "not found vm with id: " + vmId));

        if (virtualMachine.getRam().equals(flavor.getRam())
                && virtualMachine.getVCpu().equals(flavor.getVcpu())
                && virtualMachine.getRootDisk().equals(flavor.getRootDisk())) {
            throw exception(404, "Config must be different");
        }

        if (flavor.getRootDisk() < virtualMachine.getRootDisk()) {
            throw exception(400, "Disk shrinking is not supported");
        }


        ComputeServer server = computeServerRepository.findById(virtualMachine.getComputeServerId())
                .orElseThrow(() -> exception(404, "not found server with id: " + virtualMachine.getComputeServerId()));

        int diffRam = flavor.getRam() - virtualMachine.getRam();
        int diffCpu = flavor.getVcpu() - virtualMachine.getVCpu();

        VolumeDTO volume = volumeApi.checkResize(virtualMachine.getVolumeId(), flavor.getRootDisk());
        if (volume == null) {
            throw exception(400, "Không tìm thấy máy chủ lưu trữ phù hợp");
        }

        ComputeServer migrateServer = null;
        if (!(server.getRam() - server.getUsedRam() >= diffRam && server.getCpu() - server.getUsedRam() >= diffCpu)) {
            migrateServer = computeServerRepository.findBestComputeServer(
                    flavor.getVcpu(),
                    flavor.getRam()
            );

            if (migrateServer == null) {
                throw exception(400, "Cập nhật thất bại, không tìm thấy máy chủ phù hợp");
            }
        }

        if(migrateServer == null) {
            // storage server doesn't enough
            if (volume.getStorageServer() != null) {
                virtualMachineAgent.updateConfig(
                        Util.copyObject(server, Node.class),
                        VirtualMachineServiceImpl.class.getResourceAsStream("/scripts/update-config-2.sh"),
                        virtualMachine.getId(),
                        flavor.getVcpu(),
                        flavor.getRam(),
                        flavor.getRootDisk(),
                        volume.getMountPath()
                );
                volumeApi.updateSize(volume.getId(), flavor.getRootDisk(), volume.getStorageServer().getId());
            } else {
                //update config1
                virtualMachineAgent.updateConfig(
                        Util.copyObject(server, Node.class),
                        VirtualMachineServiceImpl.class.getResourceAsStream("/scripts/update-config-1.sh"),
                        virtualMachine.getId(),
                        flavor.getVcpu(),
                        flavor.getRam(),
                        flavor.getRootDisk()
                );
                volumeApi.updateSize(volume.getId(), flavor.getRootDisk(), null);
            }
            server.setUsedRam(server.getUsedRam() + diffRam);
            server.setUsedCpu(server.getUsedCpu() + diffCpu);
        } else {
            if(volume.getStorageServer() != null) {
                //update config1
                virtualMachineAgent.updateConfig(
                        Util.copyObject(server, Node.class),
                        VirtualMachineServiceImpl.class.getResourceAsStream("/scripts/update-config-3.sh"),
                        virtualMachine.getId(),
                        flavor.getVcpu(),
                        flavor.getRam(),
                        flavor.getRootDisk()
                );
            } else {
                //update config1
                virtualMachineAgent.updateConfig(
                        Util.copyObject(server, Node.class),
                        VirtualMachineServiceImpl.class.getResourceAsStream("/scripts/update-config-3.sh"),
                        virtualMachine.getId(),
                        flavor.getVcpu(),
                        flavor.getRam(),
                        flavor.getRootDisk(),
                        migrateServer.getIp()
                );
                volumeApi.updateSize(volume.getId(), flavor.getRootDisk(), null);
            }
            server.setUsedRam(server.getUsedRam() - virtualMachine.getRam());
            server.setUsedCpu(server.getUsedCpu() - virtualMachine.getVCpu());
            migrateServer.setUsedCpu(flavor.getVcpu());
            migrateServer.setUsedRam(Float.valueOf(flavor.getRam()));
            virtualMachine.setComputeServerId(migrateServer.getId());
        }

        virtualMachine.setRam(flavor.getRam());
        virtualMachine.setVCpu(flavor.getVcpu());
        virtualMachine.setRootDisk(flavor.getRootDisk());
        virtualMachineRepository.save(virtualMachine);
        computeServerRepository.save(server);
        if(migrateServer != null) computeServerRepository.save(migrateServer);
    }
}