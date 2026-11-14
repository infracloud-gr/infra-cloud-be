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
import site.viosmash.infra.entity.Flavor;
import site.viosmash.infra.entity.Server;
import site.viosmash.infra.entity.VirtualMachine;
import site.viosmash.infra.entity.VmUsageSession;
import site.viosmash.infra.mq.event.VmUpdateConfigEvent;
import site.viosmash.infra.repository.FlavorRepository;
import site.viosmash.infra.repository.ServerRepository;
import site.viosmash.infra.repository.VirtualMachineRepository;
import site.viosmash.infra.repository.VmUsageSessionRepository;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.Status;

import java.time.LocalDateTime;

@Slf4j
@Component
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class VmUpdateConfigListener {

    ServerRepository serverRepository;

    VirtualMachineAgent virtualMachineAgent;

    VirtualMachineRepository virtualMachineRepository;

    Util util;

    VmUsageSessionRepository vmUsageSessionRepository;

    FlavorRepository flavorRepository;

    @Async("taskExecutor")
    @TransactionalEventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void listenVmUpdateConfig(VmUpdateConfigEvent event) {
        Flavor flavor = this.flavorRepository.findById(event.getFlavorId()).get();
        VirtualMachine virtualMachine = this.virtualMachineRepository.findById(event.getVmId()).get();
        try {
            if (event.getDesServerId() != null && !event.getDesServerId().isEmpty()) {
                Server desServer = serverRepository
                        .findById(event.getDesServerId(), Status.ACTIVE.getValue())
                        .get();

                Server server = serverRepository
                        .findById(event.getServerId(), Status.ACTIVE.getValue())
                        .get();

                virtualMachineAgent.migrate(
                        util.copy(server, Node.class),
                        util.copy(desServer, Node.class),
                        event.getVmId()
                );

                serverRepository.releaseUsedResources(server.getId(), event.getOldCpu(), Float.valueOf(event.getOldRam()), Float.valueOf(event.getOldDisk()));

                handleUpdateConfig(desServer, virtualMachine, event);
            } else {
                Server server = serverRepository
                        .findById(event.getServerId(), Status.ACTIVE.getValue())
                        .get();

                handleUpdateConfig(server, virtualMachine, event);
            }

            vmUsageSessionRepository.updateVmUsageSessionStatus(virtualMachine.getId());

            site.viosmash.infra.entity.VmUsageSession session = new site.viosmash.infra.entity.VmUsageSession()
                    .setVmId(virtualMachine.getId())
                    .setUserId(virtualMachine.getCreatedUser())
                    .setServerId(virtualMachine.getServerId())
                    .setVcpu(virtualMachine.getVcpu())
                    .setRamGb(virtualMachine.getRam())
                    .setRootDiskGb(virtualMachine.getRootDisk())
                    .setPrice(flavor.getPrice())
                    .setBillingType(flavor.getBillingType())
                    .setStartedAt(java.time.LocalDateTime.now())
                    .setSessionStatus("RUNNING");
            vmUsageSessionRepository.save(session);
        } catch (Exception e) {
            log.error("Error updating config for VM {}: {}", event.getVmId(), e.getMessage(), e);
            if (event.getDesServerId() != null && !event.getDesServerId().isEmpty()) {
                serverRepository.commitUsedResources(event.getServerId(),event.getOldCpu(), Float.valueOf(event.getOldRam()), Float.valueOf(event.getOldDisk()));
                serverRepository.releaseHoldingResources(event.getDesServerId(), event.getCpu(), Float.valueOf(event.getRam()), Float.valueOf(event.getDisk()));
            } else {
                serverRepository.releaseHoldingResources(
                        event.getServerId(),
                        event.getCpu() - event.getOldCpu(),
                        Float.valueOf(event.getRam() - event.getOldRam()),
                        Float.valueOf(event.getDisk() - event.getOldDisk()));
            }
            virtualMachine.setStatus(Status.UPDATE_CONFIG_ERROR.getValue());
            this.virtualMachineRepository.save(virtualMachine);
        }
    }

    private void handleUpdateConfig(Server server, VirtualMachine virtualMachine, VmUpdateConfigEvent event) {
        virtualMachineAgent.updateConfig(
                util.copy(server, Node.class),
                virtualMachine.getId(),
                event.getCpu(),
                event.getRam(),
                event.getDisk()
        );

        int diffCpu = event.getCpu();
        float diffRam = event.getRam();
        float diffDisk = event.getDisk();
        if (event.getDesServerId() == null || event.getDesServerId().isEmpty()) {
            diffCpu = event.getCpu() - event.getOldCpu();
            diffRam = event.getRam() - event.getOldRam();
            diffDisk = event.getDisk() - event.getOldDisk();
        }

        serverRepository.commitHoldingResources(server.getId(), diffCpu, diffRam, diffDisk);

        virtualMachine.setVcpu(event.getCpu());
        virtualMachine.setRam(event.getRam());
        virtualMachine.setRootDisk(event.getDisk());
        virtualMachine.setServerId(server.getId());
        virtualMachine.setFlavorId(event.getFlavorId());
        virtualMachine.setStatus(Status.ACTIVE.getValue());
        this.virtualMachineRepository.save(virtualMachine);
    }
}
