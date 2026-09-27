package site.viosmash.infra.mq.listener;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;
import site.viosmash.infra.agent.Node;
import site.viosmash.infra.agent.VirtualMachineAgent;
import site.viosmash.infra.dto.request.VirtualMachineInstanceCreateRequest;
import site.viosmash.infra.entity.Flavor;
import site.viosmash.infra.entity.Server;
import site.viosmash.infra.entity.VirtualMachine;
import site.viosmash.infra.mq.event.VmCreationEvent;
import site.viosmash.infra.mq.event.VmMigrationEvent;
import site.viosmash.infra.repository.FlavorRepository;
import site.viosmash.infra.repository.ServerRepository;
import site.viosmash.infra.repository.VirtualMachineRepository;
import site.viosmash.infra.service.SseService;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.ServerType;
import site.viosmash.infra.util.enums.Status;

import java.util.stream.Collectors;

@Slf4j
@Component
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@RequiredArgsConstructor
public class VirtualMachineListener {

    VirtualMachineRepository virtualMachineRepository;

    ServerRepository serverRepository;

    VirtualMachineAgent virtualMachineAgent;

    SseService sseService;

    Util util;

    FlavorRepository flavorRepository;

    site.viosmash.infra.repository.VmUsageSessionRepository vmUsageSessionRepository;

    String VM_LIST_CHANNEL = "/vm-list/%s";

    @Async("taskExecutor")
    @TransactionalEventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void listenVmCreation(VmCreationEvent event) {
        VirtualMachine virtualMachine = virtualMachineRepository.findById(event.getId()).get();
        Server server = serverRepository.findById(event.getServerId()).get();

        try {
            VirtualMachineInstanceCreateRequest request = util.copy(event, VirtualMachineInstanceCreateRequest.class);
            String cephMonitors = this.serverRepository.findAllByKeyword(ServerType.STORAGE.getValue(), null, Status.ACTIVE.getValue())
                    .stream()
                    .map(storage -> storage.getIp() + ":6789")
                    .collect(Collectors.joining(","));
            if (cephMonitors == null || cephMonitors.isEmpty()) {
                throw new IllegalArgumentException("Not found storage server cluster");
            }
            request.setCephMonitors(cephMonitors);

            String result = virtualMachineAgent.create(util.copy(server, Node.class), request);

            if (result.contains("STATUS:SUCCESS")) {
                virtualMachine.setStatus(Status.ACTIVE.getValue());

                server.setUsedCpu(server.getUsedCpu() + event.getVCpu());
                server.setUsedRam(server.getUsedRam() + event.getRam());
                server.setUsedDisk(server.getUsedDisk() + event.getRootDisk());

                // Tạo billing session ngay khi VM tạo thành công.
                // Session RUNNING liên tục — VM tắt cũng tính tiền, chỉ đóng khi XÓA.
                if (vmUsageSessionRepository.findCurrentRunningSession(virtualMachine.getId()).isEmpty()) {
                    java.math.BigDecimal pricePerHour = flavorRepository
                            .findByRamAndVcpuAndRootDisk(virtualMachine.getRam(), virtualMachine.getVcpu(), virtualMachine.getRootDisk())
                            .map(Flavor::getPricePerHour)
                            .orElse(java.math.BigDecimal.ZERO);

                    site.viosmash.infra.entity.VmUsageSession session = new site.viosmash.infra.entity.VmUsageSession()
                            .setVmId(virtualMachine.getId())
                            .setUserId(virtualMachine.getCreatedUser())
                            .setServerId(virtualMachine.getServerId())
                            .setVcpu(virtualMachine.getVcpu())
                            .setRamGb(virtualMachine.getRam())
                            .setRootDiskGb(virtualMachine.getRootDisk())
                            .setPricePerHour(pricePerHour)
                            .setStartedAt(java.time.LocalDateTime.now())
                            .setSessionStatus("RUNNING");
                    vmUsageSessionRepository.save(session);
                }

                sseService.sendEvent(String.format(VM_LIST_CHANNEL, virtualMachine.getCreatedUser()), true);
            } else {
                virtualMachine.setStatus(Status.FAILED.getValue());
                sseService.sendEvent(String.format(VM_LIST_CHANNEL, virtualMachine.getCreatedUser()), false);
            }
            serverRepository.save(server);
        } catch (Exception e) {
            virtualMachine.setStatus(Status.FAILED.getValue());
            log.error("Cannot create virtual machine: {} - {}", event.getId(), e.getMessage());
        } finally {
            virtualMachineRepository.save(virtualMachine);
        }
    }

    @Async("taskExecutor")
    @TransactionalEventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void listenVmMigration(VmMigrationEvent event) {
        VirtualMachine virtualMachine = this.virtualMachineRepository
                .findById(event.getVmId())
                .orElseThrow(() -> new IllegalArgumentException("not found vm with id: " + event.getVmId()));

        Server cur = serverRepository.findById(event.getCurServerId()).get();
        Server des = serverRepository.findById(event.getDesServerId()).get();

        updateServerUtilization(cur, virtualMachine, false);
        updateServerUtilization(des, virtualMachine, true);
        virtualMachineAgent.migrate(util.copy(cur, Node.class), util.copy(des, Node.class), event.getVmId());
    }

    private void updateServerUtilization(Server server, VirtualMachine vm, boolean adding) {
        if (adding) {
            server.setUsedCpu(server.getUsedCpu() + vm.getVcpu());
            server.setUsedRam(server.getUsedRam() + vm.getRam());
            server.setUsedDisk(server.getUsedDisk() + vm.getRootDisk());
        } else {
            server.setUsedCpu(Math.max(0, server.getUsedCpu() - vm.getVcpu()));
            server.setUsedRam(Math.max(0, server.getUsedRam() - vm.getRam()));
            server.setUsedDisk(Math.max(0, server.getUsedDisk() - vm.getRootDisk()));
        }
        serverRepository.save(server);
    }
}
