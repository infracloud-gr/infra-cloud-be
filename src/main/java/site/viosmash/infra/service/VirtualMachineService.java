package site.viosmash.infra.service;

import jakarta.annotation.Resource;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationContext;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.viosmash.infra.agent.Node;
import site.viosmash.infra.agent.VirtualMachineAgent;
import site.viosmash.infra.config.RebalanceConfig;
import site.viosmash.infra.dto.request.*;
import site.viosmash.infra.dto.response.ServerResponse;
import site.viosmash.infra.dto.response.SubnetResponse;
import site.viosmash.infra.dto.response.VirtualMachineResponse;
import site.viosmash.infra.entity.*;
import site.viosmash.infra.exception.ServiceException;
import site.viosmash.infra.mq.event.VmCreationEvent;
import site.viosmash.infra.mq.event.VmEvacuationEvent;
import site.viosmash.infra.mq.event.VmUpdateConfigEvent;
import site.viosmash.infra.repository.*;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.aspect.log.LogActivity;
import site.viosmash.infra.util.enums.Module;
import site.viosmash.infra.util.enums.*;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@FieldDefaults(makeFinal = true, level = AccessLevel.PRIVATE)
@RequiredArgsConstructor
public class VirtualMachineService {

    VirtualMachineRepository virtualMachineRepository;

    FlavorRepository flavorRepository;

    ServerRepository serverRepository;

    UserWalletRepository userWalletRepository;

    VmUsageSessionRepository vmUsageSessionRepository;

    SSHKeyRepository sshKeyRepository;

    SubnetRepository subnetRepository;

    PortService portService;

    VirtualMachineAgent virtualMachineAgent;

    VolumeService volumeService;

    CloudImageRepository cloudImageRepository;

    NetworkRepository networkRepository;

    RouterRepository routerRepository;

    RouterService routerService;

    Util util;

    ApplicationContext context;

    PortForwardingRepository portForwardingRepository;

    @NonFinal
    @Resource
    RebalanceConfig rebalanceConfig;

    @Transactional
    @LogActivity(action = Action.CREATE, module = Module.VIRTUAL_MACHINE, description = "Tạo máy ảo #{#req.name}")
    public void create(VirtualMachineCreateRequest req) {
        String currentUserId = util.getUser().getId();
        UserWallet wallet = userWalletRepository.findByUserId(currentUserId).orElse(null);
        if (wallet == null || wallet.getBalance().compareTo(BigDecimal.ZERO) <= 0 || !"ACTIVE".equals(wallet.getWalletStatus())) {
            throw new IllegalArgumentException("Số dư ví không đủ hoặc ví đang bị tạm khóa. Vui lòng nạp tiền vào ví trước khi tạo máy ảo.");
        }

        Flavor flavor = flavorRepository.findById(req.getFlavorId())
                .orElseThrow(() -> new IllegalArgumentException("not found flavor: " + req.getFlavorId()));

        Server computeServer = this.serverRepository.findAllByKeyword(ServerType.COMPUTE.getValue(), null, Status.ACTIVE.getValue())
                .stream()
                .filter(server -> {
                    return server.getCpuRemaining() >= flavor.getVcpu()
                            && server.getRamRemaining() >= flavor.getRam()
                            && server.getCpuUsagePercent() <= rebalanceConfig.getCpuMaxThreshold()
                            && server.getRamUsagePercent() <= rebalanceConfig.getRamMaxThreshold();
                })
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy máy chủ phù hợp để tạo máy ảo"));

        // Hold resources on the selected server before proceeding.
        // Prevents double-allocation when concurrent create() requests race to pick the same server.
        int held = serverRepository.allocateHoldingResources(
                computeServer.getId(),
                flavor.getVcpu(),
                Float.valueOf(flavor.getRam()),
                Float.valueOf(flavor.getRootDisk())
        );
        if (held == 0) {
            throw new IllegalArgumentException("Không thể giữ tài nguyên trên máy chủ, vui lòng thử lại");
        }

        VirtualMachine virtualMachine = new VirtualMachine()
                .setName(Arrays.stream(Optional.of(req.getName()).orElse(UUID.randomUUID().toString()).split("\\s+")).collect(Collectors.joining("-")))
                .setSubnetId(req.getSubnetId())
                .setFlavorId(flavor.getId())
                .setRam(flavor.getRam())
                .setRootDisk(flavor.getRootDisk())
                .setServerId(computeServer.getId())
                .setPassword((req.getPassword() == null || req.getPassword().isEmpty()) ? UUID.randomUUID().toString().substring(0, 8) : req.getPassword())
                .setVcpu(flavor.getVcpu());

        SSHKey sshKey = sshKeyRepository.findById(req.getSshKeyId()).orElse(null);
        if (sshKey != null) {
            virtualMachine.setSshId(sshKey.getId());
        }

        /**
         * create a port and allocate ip to virtual machine
         */
        SubnetResponse subnet = subnetRepository.findOneById(req.getSubnetId());

        Network network = networkRepository.findById(subnet.getNetworkId())
                .orElseThrow(() -> new IllegalArgumentException("not found network with id: " + subnet.getNetworkId()));

        Port port = portService.createNewPort(PortCreateRequest.builder()
                .status(Status.ACTIVE.getValue())
                .subnetId(subnet.getId())
                .deviceId(virtualMachine.getId())
                .deviceType(DeviceType.VM_INSTANCE.getValue())
                .build());
        virtualMachine.setPortId(port.getId());
        virtualMachine.setIp(port.getIp());

        /**
         * path of os cloud image
         */
        CloudImage cloudImage = cloudImageRepository
                .findById(req.getCloudImageId())
                .orElseThrow(() -> new IllegalArgumentException("not found cloud image with id: " + req.getCloudImageId()));
        virtualMachine.setCloudImageId(cloudImage.getId());

        Router router = routerService.create(new RouterCreateRequest()
                .setType(RouterType.INTERNAL.getValue())
                .setNetworkId(subnet.getNetworkId())
                .setName("internal-router"));

        PortCreateRequest portRequest = PortCreateRequest.builder()
                .status(Status.ACTIVE.getValue())
                .subnetId(subnet.getId())
                .deviceId(router.getId())
                .deviceType(DeviceType.ROUTER.getValue())
                .build();
        portService.createNewPort(portRequest);

        String code = "VM_" + UUID.randomUUID().toString().substring(0, 8);
        while (virtualMachineRepository.findByCode(code).isPresent()) {
            code = UUID.randomUUID().toString().substring(0, 8);
        }
        virtualMachine.setCode(code);
        virtualMachine.setStatus(Status.CREATING.getValue());
        this.virtualMachineRepository.save(virtualMachine);

        VmCreationEvent event = new VmCreationEvent()
                .setMac(port.getMacAddress())
                .setIp(port.getIp())
                .setCloudImagePath(Constant.CLOUD_IMAGE_FOLDER + cloudImage.getName())
                .setGateway(subnet.getGatewayIp())
                .setName(virtualMachine.getName())
                .setPassword(virtualMachine.getPassword())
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
                .setSshPublicKey(sshKey == null ? null : sshKey.getPublicKey())
                .setServerId(computeServer.getId());
        context.publishEvent(event);
    }

    @Transactional
    public void recreate(String id) {
        VirtualMachine vm = this.virtualMachineRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy máy ảo"));

        Server computeServer = this.serverRepository.findAllByKeyword(ServerType.COMPUTE.getValue(), null, Status.ACTIVE.getValue())
                .stream()
                .filter(server -> {
                    return server.getCpuRemaining() >= vm.getVcpu()
                            && server.getRamRemaining() >= vm.getRam()
                            && server.getCpuUsagePercent() <= rebalanceConfig.getCpuMaxThreshold()
                            && server.getRamUsagePercent() <= rebalanceConfig.getRamMaxThreshold();
                })
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy máy chủ phù hợp để tạo máy ảo"));

        vm.setServerId(computeServer.getId());

        Port port = portService.getPortRepository().findOneByKeyword(
                null, null, null, null, DeviceType.VM_INSTANCE.getValue(),
                vm.getId(), PortType.NORMAL.getValue(), null, null
        ).orElseThrow(() -> new IllegalArgumentException("Máy ảo này đang bị lỗi, vui lòng xóa đi rồi tạo lại"));

        SubnetResponse subnet = subnetRepository.findOneById(port.getSubnetId());

        Network network = networkRepository.findById(subnet.getNetworkId())
                .orElseThrow(() -> new IllegalArgumentException("not found network with id: " + subnet.getNetworkId()));

        /**
         * path of os cloud image
         */
        CloudImage cloudImage = cloudImageRepository
                .findById(vm.getCloudImageId())
                .orElseThrow(() -> new IllegalArgumentException("not found cloud image with id: " + vm.getCloudImageId()));

        SSHKey sshKey = sshKeyRepository.findById(vm.getSshId()).orElse(null);

        Router router = routerService.create(new RouterCreateRequest()
                .setType(RouterType.INTERNAL.getValue())
                .setNetworkId(subnet.getNetworkId())
                .setName("internal-router"));

        PortCreateRequest portRequest = PortCreateRequest.builder()
                .status(Status.ACTIVE.getValue())
                .subnetId(subnet.getId())
                .deviceId(router.getId())
                .deviceType(DeviceType.ROUTER.getValue())
                .build();
        portService.createNewPort(portRequest);

        vm.setStatus(Status.CREATING.getValue());
        this.virtualMachineRepository.save(vm);

        VmCreationEvent event = new VmCreationEvent()
                .setMac(port.getMacAddress())
                .setIp(port.getIp())
                .setCloudImagePath(Constant.CLOUD_IMAGE_FOLDER + cloudImage.getName())
                .setGateway(subnet.getGatewayIp())
                .setName(vm.getName())
                .setPassword(vm.getPassword())
                .setLibvirtNetwork(network.getLibvirtNetworkName())
                .setRam(vm.getRam())
                .setVCpu(vm.getVcpu())
                .setDomainNameServers(subnet.getDnsNameServers())
                .setId(vm.getId())
                .setOsVariant(cloudImage.getVariant())
                .setOs(cloudImage.getOs())
                .setRootDisk(vm.getRootDisk())
                .setCidr(subnet.getCidr())
                .setTemplate(cloudImage.getTemplate())
                .setSshPublicKey(sshKey != null ? sshKey.getPublicKey() : null);
        context.publishEvent(event);
    }

    public void evacuate(String vmId, String curServerId, String desServerId) {
        VirtualMachine vm = this.virtualMachineRepository.findById(vmId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy máy ảo"));

        vm.setServerId(desServerId);

        Port port = portService.getPortRepository().findById(vm.getPortId()).orElse(null);
        if (port == null) {
            throw new IllegalArgumentException("Lỗi port");
        }

        SubnetResponse subnet = subnetRepository.findOneById(port.getSubnetId());
        Network network = networkRepository.findById(subnet.getNetworkId()).get();
        CloudImage cloudImage = cloudImageRepository.findById(vm.getCloudImageId()).get();
        SSHKey sshKey = null;
        if (vm.getSshId() != null) {
            sshKey = sshKeyRepository.findById(vm.getSshId()).orElse(null);
        }

        vm.setStatus(Status.MIGRATING.getValue());
        this.virtualMachineRepository.save(vm);

        VmEvacuationEvent event = new VmEvacuationEvent()
                .setCurServerId(curServerId)
                .setDesServerId(desServerId)
                .setMac(port.getMacAddress())
                .setIp(port.getIp())
                .setCloudImagePath(Constant.CLOUD_IMAGE_FOLDER + cloudImage.getName())
                .setGateway(subnet.getGatewayIp())
                .setName(vm.getName())
                .setPassword(vm.getPassword())
                .setLibvirtNetwork(network.getLibvirtNetworkName())
                .setRam(vm.getRam())
                .setVCpu(vm.getVcpu())
                .setDomainNameServers(subnet.getDnsNameServers())
                .setId(vm.getId())
                .setOsVariant(cloudImage.getVariant())
                .setOs(cloudImage.getOs())
                .setRootDisk(vm.getRootDisk())
                .setCidr(subnet.getCidr())
                .setTemplate(cloudImage.getTemplate())
                .setSshPublicKey(sshKey != null ? sshKey.getPublicKey() : null);
        context.publishEvent(event);
    }

    @Transactional
    @LogActivity(action = Action.DELETE, module = Module.VIRTUAL_MACHINE, description = "Xóa máy ảo #{#vmId}")
    public void delete(String vmId) {
        VirtualMachine virtualMachine = this.virtualMachineRepository
                .findById(vmId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy máy ảo với id: " + vmId));

        // Close running billing usage session
        vmUsageSessionRepository.findCurrentRunningSession(vmId).ifPresent(session -> {
            LocalDateTime now = LocalDateTime.now();
            session.setStoppedAt(now)
                    .setDurationSeconds(Duration.between(session.getStartedAt(), now).getSeconds())
                    .setSessionStatus("CLOSED");
            vmUsageSessionRepository.save(session);
        });

//        portForwardingRepository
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

        virtualMachineAgent.delete(util.copy(server, Node.class), vmId);
        volumeService.getVolumeAgent().delete(util.copy(server, Node.class), virtualMachine.getImage());
        this.virtualMachineRepository.deleteById(vmId);
    }

    public Page<VirtualMachineResponse> getList(Pageable pageable, String keyword, Integer status) {
        User user = util.getUser();
        String userId = null;

        if (user.getRoleType().equals(RoleType.USER.getValue())) {
            userId = user.getId();
        }

        if (keyword != null) {
            keyword = "%" + keyword.toLowerCase() + "%";
        } else {
            keyword = "%%";
        }

        return virtualMachineRepository.findAllByKeyword(pageable, keyword, status, userId);
    }

    @LogActivity(action = Action.UPDATE, module = Module.VIRTUAL_MACHINE, description = "Tắt máy ảo #{#id}")
    public void turnOff(String id) {
        VirtualMachine virtualMachine = this.virtualMachineRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("not found vm with id: " + id));

        ServerResponse computeServer = serverRepository
                .findOneByIdAndStatus(virtualMachine.getServerId(), Status.ACTIVE.getValue())
                .orElseThrow(() -> new IllegalArgumentException("not found server with id: " + virtualMachine.getServerId()));

        virtualMachineAgent.shutdown(util.copy(computeServer, Node.class), virtualMachine.getId());

        virtualMachine.setStatus(Status.INACTIVE.getValue());
        this.virtualMachineRepository.save(virtualMachine);
        // NOTE: Billing session giữ nguyên RUNNING khi VM tắt.
        // VM tồn tại = tính tiền (giống DigitalOcean/Linode).
        // Session chỉ đóng khi VM bị XÓA.
    }

    @LogActivity(action = Action.UPDATE, module = Module.VIRTUAL_MACHINE, description = "Bật máy ảo #{#id}")
    public void turnOn(String id) {
        VirtualMachine virtualMachine = this.virtualMachineRepository
                .findById(id)
                .orElseThrow(() -> new IllegalArgumentException("not found vm with id: " + id));

        // Check wallet balance before allowing VM turnOn
        UserWallet wallet = userWalletRepository.findByUserId(virtualMachine.getCreatedUser()).orElse(null);
        if (wallet == null || wallet.getBalance().compareTo(BigDecimal.ZERO) <= 0 || !"ACTIVE".equals(wallet.getWalletStatus())) {
            throw new ServiceException("Số dư ví không đủ hoặc ví đang bị tạm khóa. Vui lòng nạp tiền vào ví trước khi bật máy ảo.");
        }

        ServerResponse serverResponse = serverRepository
                .findOneByIdAndStatus(virtualMachine.getServerId(), Status.ACTIVE.getValue())
                .orElseThrow(() -> new IllegalArgumentException("not found server with id: " + virtualMachine.getServerId()));

        virtualMachineAgent.start(util.copy(serverResponse, Node.class), virtualMachine.getId());

        virtualMachine.setStatus(Status.ACTIVE.getValue());
        this.virtualMachineRepository.save(virtualMachine);
        // NOTE: Billing session đã RUNNING từ lúc VM được tạo.
        // Không cần tạo session mới khi bật lại — VM tắt vẫn đang được tính tiền.
    }

    public VirtualMachineResponse getById(String vmId) {
        return this.virtualMachineRepository
                .findDetailById(vmId)
                .orElseThrow(() -> new IllegalArgumentException("not found vm with id: " + vmId));
    }

    @Transactional
    public void updateConfig(VirtualMachineUpdateConfigRequest request) throws IOException {
        Flavor flavor = this.flavorRepository
                .findById(request.getFlavorId())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy cấu hình: " + request.getFlavorId()));

        VirtualMachine virtualMachine = virtualMachineRepository
                .findById(request.getId())
                .filter(r -> r.getStatus() == Status.ACTIVE.getValue())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy máy ảo" + request.getId()));
        virtualMachine.setStatus(Status.UPDATING_CONFIG.getValue());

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
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy máy chủ ảo hóa"));

        int diffCpu = flavor.getVcpu() - virtualMachine.getVcpu();
        int diffRam = flavor.getRam() - virtualMachine.getRam();
        int diffDisk = flavor.getRootDisk() - virtualMachine.getRootDisk();

        VmUpdateConfigEvent updateConfigEvent = new VmUpdateConfigEvent();
        updateConfigEvent.setOldCpu(virtualMachine.getVcpu());
        updateConfigEvent.setOldRam(virtualMachine.getRam());
        updateConfigEvent.setOldDisk(virtualMachine.getRootDisk());
        updateConfigEvent.setCpu(flavor.getVcpu());
        updateConfigEvent.setRam(flavor.getRam());
        updateConfigEvent.setDisk(flavor.getRootDisk());
        updateConfigEvent.setVmId(virtualMachine.getId());
        updateConfigEvent.setServerId(server.getId());
        updateConfigEvent.setFlavorId(flavor.getId());

        // In-place update check
        if (server.getRamUsagePercent() <= rebalanceConfig.getRamMaxThreshold()
                && server.getCpuUsagePercent() <= rebalanceConfig.getCpuMaxThreshold()
                && server.getDiskUsagePercent() <= rebalanceConfig.getDiskMaxThreshold()) {

            int updated = serverRepository.allocateHoldingResources(server.getId(), diffCpu, Float.valueOf(diffRam), Float.valueOf(diffDisk));
            if (updated > 0) {
                context.publishEvent(updateConfigEvent);
                return;
            }
        }

        // Migration needed
        List<Server> targetServers = serverRepository.findServersForMigration(
                ServerType.COMPUTE.getValue(),
                Status.ACTIVE.getValue(),
                server.getId(),
                rebalanceConfig.getCpuMaxThreshold(),
                rebalanceConfig.getRamMaxThreshold(),
                rebalanceConfig.getDiskMaxThreshold(),
                flavor.getVcpu(),
                Float.valueOf(flavor.getRam()),
                Float.valueOf(flavor.getRootDisk()),
                org.springframework.data.domain.PageRequest.of(0, 1)
        );

        if (targetServers.isEmpty()) {
            virtualMachine.setStatus(Status.ACTIVE.getValue());
            virtualMachineRepository.save(virtualMachine);
            throw new IllegalArgumentException("Không tìm thấy máy chủ ảo hóa trong pool server đủ tài nguyên để migrate");
        }

        Server desServer = targetServers.get(0);
        int updated = serverRepository.allocateHoldingResources(
                desServer.getId(),
                flavor.getVcpu(),
                Float.valueOf(flavor.getRam()),
                Float.valueOf(flavor.getRootDisk())
        );
        
        if (updated == 0) {
            virtualMachine.setStatus(Status.ACTIVE.getValue());
            virtualMachineRepository.save(virtualMachine);
            throw new IllegalArgumentException("Lỗi xung đột dữ liệu: Không thể cấp phát tài nguyên trên máy chủ đích");
        }

        updateConfigEvent.setDesServerId(desServer.getId());

        virtualMachine.setStatus(Status.MIGRATING.getValue());
        virtualMachineRepository.save(virtualMachine);
        context.publishEvent(updateConfigEvent);
    }

    public void rebuild(VirtualMachineRebuildRequest request) {

    }

    @Transactional
    @LogActivity(module = Module.VIRTUAL_MACHINE, action = Action.UPDATE, description = "Thay đổi mật khẩu máy ảo #{#request.id}")
    public void changePassword(VirtualMachineChangePasswordRequest request) {
        VirtualMachine virtualMachine = this.virtualMachineRepository
                .findById(request.getId())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy máy ảo với id: " + request.getId()));

        Server computeServer = serverRepository
                .findById(virtualMachine.getServerId(), Status.ACTIVE.getValue())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy máy chủ ảo hóa với id: " + virtualMachine.getServerId()));

        Router router = routerRepository.findBySubnetId(virtualMachine.getSubnetId())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy router cho subnet"));

        virtualMachineAgent.changePassword(util.copy(computeServer, Node.class), router.getInstanceName(), virtualMachine.getIp(), virtualMachine.getPassword(), request.getNewPassword());

        virtualMachine.setPassword(request.getNewPassword());
        this.virtualMachineRepository.save(virtualMachine);
    }
}