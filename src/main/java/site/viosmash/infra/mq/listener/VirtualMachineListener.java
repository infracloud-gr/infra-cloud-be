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
import site.viosmash.infra.mq.event.VmEvacuationEvent;
import site.viosmash.infra.mq.event.VmMigrationEvent;
import site.viosmash.infra.mq.event.VmUpdateConfigEvent;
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

                // Commit holding -> used atomically (holding was pre-allocated in VirtualMachineService.create())
                serverRepository.commitHoldingResources(
                        server.getId(),
                        event.getVCpu(),
                        Float.valueOf(event.getRam()),
                        Float.valueOf(event.getRootDisk())
                );

                if (vmUsageSessionRepository.findCurrentRunningSession(virtualMachine.getId()).isEmpty()) {
                    Flavor flavor = flavorRepository.findById(virtualMachine.getFlavorId()).orElse(null);
                    java.math.BigDecimal price = flavor != null ? flavor.getPrice() : java.math.BigDecimal.ZERO;
                    Integer billingType = flavor != null ? flavor.getBillingType() : null;

                    site.viosmash.infra.entity.VmUsageSession session = new site.viosmash.infra.entity.VmUsageSession()
                            .setVmId(virtualMachine.getId())
                            .setUserId(virtualMachine.getCreatedUser())
                            .setServerId(virtualMachine.getServerId())
                            .setVcpu(virtualMachine.getVcpu())
                            .setRamGb(virtualMachine.getRam())
                            .setRootDiskGb(virtualMachine.getRootDisk())
                            .setPrice(price)
                            .setBillingType(billingType)
                            .setStartedAt(java.time.LocalDateTime.now())
                            .setSessionStatus("RUNNING");
                    vmUsageSessionRepository.save(session);
                }

                sseService.sendEvent(String.format(VM_LIST_CHANNEL, virtualMachine.getCreatedUser()), true);
            } else {
                // Release holding resources — VM creation failed on the agent side.
                serverRepository.releaseHoldingResources(
                        server.getId(),
                        event.getVCpu(),
                        Float.valueOf(event.getRam()),
                        Float.valueOf(event.getRootDisk())
                );
                virtualMachine.setStatus(Status.FAILED.getValue());
                sseService.sendEvent(String.format(VM_LIST_CHANNEL, virtualMachine.getCreatedUser()), false);
            }
        } catch (Exception e) {
            // Release holding resources — exception during VM creation.
            serverRepository.releaseHoldingResources(
                    server.getId(),
                    event.getVCpu(),
                    Float.valueOf(event.getRam()),
                    Float.valueOf(event.getRootDisk())
            );
            virtualMachine.setStatus(Status.FAILED.getValue());
            log.error("Cannot create virtual machine: {} - {}", event.getId(), e.getMessage());
        } finally {
            virtualMachineRepository.save(virtualMachine);
        }
    }

    @Async("taskExecutor")
    @TransactionalEventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void listenVmEvacuation(VmEvacuationEvent event) {
        VirtualMachine virtualMachine = virtualMachineRepository.findById(event.getId()).get();
        Server cur = serverRepository.findById(event.getCurServerId()).get();
        Server des = serverRepository.findById(event.getDesServerId()).get();

        try {
            VirtualMachineInstanceCreateRequest request = util.copy(event, VirtualMachineInstanceCreateRequest.class);
            String cephMonitors = this.serverRepository.findAllByKeyword(ServerType.STORAGE.getValue(), null, Status.ACTIVE.getValue())
                    .stream()
                    .map(storage -> storage.getIp() + ":6789")
                    .collect(Collectors.joining(","));
            request.setCephMonitors(cephMonitors);

            String result = virtualMachineAgent.create(util.copy(des, Node.class), request);

            if (result.contains("STATUS:SUCCESS")) {
                virtualMachine.setStatus(Status.ACTIVE.getValue());

                serverRepository.releaseUsedResources(cur.getId(), event.getVCpu(), Float.valueOf(event.getRam()), Float.valueOf(event.getRootDisk()));
                serverRepository.commitHoldingResources(des.getId(), event.getVCpu(), Float.valueOf(event.getRam()), Float.valueOf(event.getRootDisk()));

                sseService.sendEvent(String.format(VM_LIST_CHANNEL, virtualMachine.getCreatedUser()), true);
            } else {
                virtualMachine.setStatus(Status.MIGRATE_FAILED.getValue());
                virtualMachine.setServerId(cur.getId());
                serverRepository.releaseHoldingResources(des.getId(), event.getVCpu(), Float.valueOf(event.getRam()), Float.valueOf(event.getRootDisk()));
                sseService.sendEvent(String.format(VM_LIST_CHANNEL, virtualMachine.getCreatedUser()), false);
            }
        } catch (Exception e) {
            virtualMachine.setStatus(Status.MIGRATE_FAILED.getValue());
            virtualMachine.setServerId(cur.getId());
            serverRepository.releaseHoldingResources(des.getId(), event.getVCpu(), Float.valueOf(event.getRam()), Float.valueOf(event.getRootDisk()));
            log.error("Cannot evacuate virtual machine: {} - {}", event.getId(), e.getMessage());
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

        try {
            // Perform live migration via virsh migrate (blocking until done)
            virtualMachineAgent.migrate(
                    util.copy(cur, Node.class),
                    util.copy(des, Node.class),
                    event.getVmId()
            );

            // Release used resources on the source
            serverRepository.releaseUsedResources(
                    cur.getId(),
                    event.getVcpu(),
                    Float.valueOf(event.getRam()),
                    Float.valueOf(event.getRootDisk())
            );

            // Commit holding → used on the destination
            serverRepository.commitHoldingResources(
                    des.getId(),
                    event.getVcpu(),
                    Float.valueOf(event.getRam()),
                    Float.valueOf(event.getRootDisk())
            );

            virtualMachine.setServerId(des.getId());
            virtualMachine.setStatus(Status.ACTIVE.getValue());
            log.info("[Evacuate] VM {} migrated successfully from {} to {}",
                    event.getVmId(), cur.getName(), des.getName());

        } catch (Exception ex) {
            // Roll back the pre-allocated holding on the destination to avoid leaks
            serverRepository.releaseHoldingResources(
                    des.getId(),
                    event.getVcpu(),
                    Float.valueOf(event.getRam()),
                    Float.valueOf(event.getRootDisk())
            );
            virtualMachine.setStatus(Status.MIGRATE_FAILED.getValue());
            log.error("[Evacuate] Failed to migrate VM {} (id={}): {}",
                    event.getVmId(), event.getVmId(), ex.getMessage(), ex);
        } finally {
            virtualMachineRepository.save(virtualMachine);
        }
    }
}

