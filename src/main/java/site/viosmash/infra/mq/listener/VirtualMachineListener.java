package site.viosmash.infra.mq.listener;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import site.viosmash.infra.agent.Node;
import site.viosmash.infra.agent.VirtualMachineAgent;
import site.viosmash.infra.dto.request.VirtualMachineInstanceCreateRequest;
import site.viosmash.infra.entity.Server;
import site.viosmash.infra.entity.VirtualMachine;
import site.viosmash.infra.mq.event.VmCreationEvent;
import site.viosmash.infra.mq.event.VmMigrationEvent;
import site.viosmash.infra.repository.PortRepository;
import site.viosmash.infra.repository.ServerRepository;
import site.viosmash.infra.repository.VirtualMachineRepository;
import site.viosmash.infra.repository.VolumeRepository;
import site.viosmash.infra.service.SseService;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.DeviceType;
import site.viosmash.infra.util.enums.Status;

@Slf4j
@Component
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@RequiredArgsConstructor
public class VirtualMachineListener {

    VirtualMachineRepository virtualMachineRepository;

    VolumeRepository volumeRepository;

    PortRepository portRepository;

    ServerRepository serverRepository;

    VirtualMachineAgent virtualMachineAgent;

    SseService sseService;

    Util util;

    String VM_LIST_CHANNEL = "/vm-list/%s";

    @Async("taskExecutor")
    @EventListener
    public void listenVmCreation(VmCreationEvent event) {
        VirtualMachine virtualMachine = virtualMachineRepository.findById(event.getId()).get();
        Server server = serverRepository.findById(event.getServerId()).get();

        try {
            VirtualMachineInstanceCreateRequest request = util.copy(event, VirtualMachineInstanceCreateRequest.class);
            String result = virtualMachineAgent.create(util.copy(server, Node.class), request);

            if (result.contains("STATUS:SUCCESS")) {
                virtualMachine.setStatus(Status.ACTIVE.getValue());

                server.setUsedCpu(server.getUsedCpu() + event.getVCpu());
                server.setUsedRam(server.getUsedRam() + event.getRam());

                sseService.sendEvent(String.format(VM_LIST_CHANNEL, virtualMachine.getCreatedUser()), true);
            } else {
                virtualMachine.setStatus(Status.FAILED.getValue());
                sseService.sendEvent(String.format(VM_LIST_CHANNEL, virtualMachine.getCreatedUser()), false);
            }
            serverRepository.save(server);
        } catch (Exception e) {
            virtualMachine.setStatus(Status.FAILED.getValue());
            e.printStackTrace();
            log.error("Cannot create virtual machine: {}", event.getId());
        } finally {
            virtualMachineRepository.save(virtualMachine);
        }
    }

    @Async("taskExecutor")
    @EventListener
    @Transactional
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
