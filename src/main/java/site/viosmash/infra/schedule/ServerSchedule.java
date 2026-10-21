package site.viosmash.infra.schedule;

import jakarta.annotation.Resource;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationContext;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import site.viosmash.infra.agent.Node;
import site.viosmash.infra.config.RebalanceConfig;
import site.viosmash.infra.dto.response.VirtualMachineResponse;
import site.viosmash.infra.entity.Server;
import site.viosmash.infra.entity.VirtualMachine;
import site.viosmash.infra.mq.event.VmMigrationEvent;
import site.viosmash.infra.repository.ServerRepository;
import site.viosmash.infra.repository.VirtualMachineRepository;
import site.viosmash.infra.service.SshService;
import site.viosmash.infra.service.VirtualMachineService;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.ServerType;
import site.viosmash.infra.util.enums.Status;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
@FieldDefaults(makeFinal = true, level = AccessLevel.PRIVATE)
public class ServerSchedule {

    ServerRepository serverRepository;

    SshService sshService;

    VirtualMachineRepository virtualMachineRepository;

    VirtualMachineService virtualMachineService;

    @NonFinal
    @Resource
    RebalanceConfig rebalanceConfig;

    Util util;

    ApplicationContext context;

    @Scheduled(fixedRate = 5000)
    public void updateVncToken() {
        String command = """
                    mkdir -p ~/novnc
                    outfile=~/novnc/console
                    : > "$outfile"
                
                    virsh list --name | sed '/^$/d' | while read -r vm; do
                      display=$(virsh vncdisplay "$vm" | sed -n 's/.*://p')
                      port=$((5900 + display))
                      echo "$vm: 127.0.0.1:$port" >> "$outfile"
                    done
                """;

        try {
            List<Server> computeServers = serverRepository.findAllByKeyword(
                    ServerType.COMPUTE.getValue(),
                    null,
                    Status.ACTIVE.getValue()
            );
            for (Server server : computeServers) {
                Node computeNode = util.copy(server, Node.class);
                sshService.executeCommand(
                        computeNode,
                        String.format(command)
                );
            }
        } catch (Exception ex) {
            log.error("Command invalid or server disabled: {}", ex);
        }
    }

    @Scheduled(fixedRate = 5000)
    public void checkServerHealth() {
        List<Server> servers = serverRepository.findAllByKeyword(
                null, null, null
        );
        if (CollectionUtils.isEmpty(servers)) return;

        for (Server server : servers) {
            if (server.getStatus() != Status.DELETED.getValue()) {
                int status = sshService.isServerAlive(util.copy(server, Node.class), 1500);
                if (server.getStatus() != status) {
                    serverRepository.updateStatus(server.getId(), status);
                }
            }
        }
    }

    @Scheduled(fixedDelayString = "${schedule.server.rebalance.interval-milliseconds}")
    @Transactional
    public void loadBalance() {
        if (!rebalanceConfig.isEnabled()) {
            return;
        }

        List<Server> servers = serverRepository.findAllByKeyword(
                ServerType.COMPUTE.getValue(), null, Status.ACTIVE.getValue()
        );

        if (servers.size() < 2) {
            return;
        }

        // Classify servers — same thresholds used everywhere in the system
        List<Server> overloadedServers = servers.stream()
                .filter(s -> s.getRamUsagePercent() >= rebalanceConfig.getRamMaxThreshold()
                        || s.getCpuUsagePercent() >= rebalanceConfig.getCpuMaxThreshold())
                .sorted((s1, s2) -> Double.compare(
                        (s2.getCpuUsagePercent() + s2.getRamUsagePercent()),
                        (s1.getCpuUsagePercent() + s1.getRamUsagePercent())))
                .collect(Collectors.toList());

        if (overloadedServers.isEmpty()) return;

        log.info("[LoadBalance] Found {}/{} overloaded servers", overloadedServers.size(), servers.size());

        int migrationCount = 0;
        int maxMigrations = rebalanceConfig.getMaxMigrationsPerCycle();

        for (Server overloadedServer : overloadedServers) {
            if (migrationCount >= maxMigrations) {
                log.info("[LoadBalance] Reached max migrations per cycle: {}", maxMigrations);
                break;
            }

            // Sort smallest VMs first — less disruptive, easier to place
            List<VirtualMachineResponse> vmsToMigrate = virtualMachineRepository
                    .findAllByKeyword(Status.ACTIVE.getValue(), null, overloadedServer.getId())
                    .stream()
                    .sorted((vm1, vm2) -> Integer.compare(
                            vm1.getRam() + vm1.getVCpu(),
                            vm2.getRam() + vm2.getVCpu()))
                    .collect(Collectors.toList());

            for (VirtualMachineResponse vm : vmsToMigrate) {
                if (migrationCount >= maxMigrations) break;

                // Stop migrating from this server once it's back within acceptable range
                if (overloadedServer.getRamUsagePercent() < rebalanceConfig.getRamMaxThreshold()
                        && overloadedServer.getCpuUsagePercent() < rebalanceConfig.getCpuMaxThreshold()) {
                    break;
                }

                // DB-level capacity query: same as updateConfig & migrateVmSchedule
                List<Server> candidates = serverRepository.findServersForMigration(
                        ServerType.COMPUTE.getValue(),
                        Status.ACTIVE.getValue(),
                        overloadedServer.getId(),
                        rebalanceConfig.getCpuMaxThreshold(),
                        rebalanceConfig.getRamMaxThreshold(),
                        rebalanceConfig.getDiskMaxThreshold(),
                        vm.getVCpu(),
                        Float.valueOf(vm.getRam()),
                        Float.valueOf(vm.getRootDisk()),
                        PageRequest.of(0, 1)
                );

                if (candidates.isEmpty()) {
                    log.warn("[LoadBalance] No destination found for VM {} (id={})", vm.getName(), vm.getId());
                    continue;
                }

                Server desServer = candidates.get(0);

                // Optimistic resource lock — prevents double-booking in the same cycle
                int allocated = serverRepository.allocateHoldingResources(
                        desServer.getId(),
                        vm.getVCpu(),
                        Float.valueOf(vm.getRam()),
                        Float.valueOf(vm.getRootDisk())
                );

                if (allocated == 0) {
                    log.warn("[LoadBalance] Resource allocation race lost for VM {} on server {}; skipping",
                            vm.getName(), desServer.getName());
                    continue;
                }

                log.info("[LoadBalance] Migrating VM {} from {} → {} (cpu={}, ram={} GB)",
                        vm.getName(), overloadedServer.getName(), desServer.getName(),
                        vm.getVCpu(), vm.getRam());

                virtualMachineRepository.updateStatus(vm.getId(), Status.MIGRATING.getValue());

                VmMigrationEvent event = new VmMigrationEvent();
                event.setVmId(vm.getId());
                event.setCurServerId(overloadedServer.getId());
                event.setDesServerId(desServer.getId());
                event.setVcpu(vm.getVCpu());
                event.setRam(vm.getRam());
                event.setRootDisk(vm.getRootDisk());

                context.publishEvent(event);
                migrationCount++;

                // Update in-memory view of the overloaded server so subsequent
                // iterations in this cycle don't over-migrate from it
//                overloadedServer.setUsedCpu(Math.max(0, overloadedServer.getUsedCpu() - vm.getVCpu()));
//                overloadedServer.setUsedRam(Math.max(0, overloadedServer.getUsedRam() - vm.getRam()));
            }
        }

        log.info("[LoadBalance] Cycle complete. Scheduled {} migration(s)", migrationCount);
    }


    /**
     * Emergency evacuation job – mirrors OpenStack's host-evacuate behaviour.
     *
     * Periodically scans every INACTIVE compute node.  For each VM still
     * sitting on a downed host the scheduler:
     *  1. Finds the best ACTIVE destination using the same capacity-aware
     *     query that updateConfig uses (findServersForMigration).
     *  2. Pre-allocates (holds) resources on the destination atomically
     *     (allocateHoldingResources) to prevent double-booking.
     *  3. Publishes a VmMigrationEvent that the async listener will consume
     *     to perform the actual virsh migrate + resource commit/release.
     *
     * This keeps the scheduler non-blocking and consistent with the rest of
     * the resource-management design.
     */
    @Scheduled(fixedRateString = "${schedule.server.hard-migrate.fixed-rate}")
    @Transactional
    public void migrateVmSchedule() {
        List<Server> inactiveServers = this.serverRepository.findAllByKeyword(
                ServerType.COMPUTE.getValue(), null, Status.INACTIVE.getValue()
        );

        if (inactiveServers.isEmpty()) return;

        for (Server downedServer : inactiveServers) {
            List<VirtualMachineResponse> vms = this.virtualMachineRepository
                    .findAllByKeyword(
                            List.of(Status.ACTIVE.getValue(), Status.MIGRATE_FAILED.getValue(), Status.INACTIVE.getValue()),
                            null,
                            downedServer.getId()
                    );

            if (vms.isEmpty()) continue;

            log.info("[Evacuate] Server {} is INACTIVE, found {} VM(s) to migrate",
                    downedServer.getName(), vms.size());

            for (VirtualMachineResponse vm : vms) {
                try {
                    // Find best destination – excludes the downed server itself
                    List<Server> candidates = serverRepository.findServersForMigration(
                            ServerType.COMPUTE.getValue(),
                            Status.ACTIVE.getValue(),
                            downedServer.getId(),
                            rebalanceConfig.getCpuMaxThreshold(),
                            rebalanceConfig.getRamMaxThreshold(),
                            rebalanceConfig.getDiskMaxThreshold(),
                            vm.getVCpu(),
                            Float.valueOf(vm.getRam()),
                            Float.valueOf(vm.getRootDisk()),
                            PageRequest.of(0, 1)
                    );

                    if (candidates.isEmpty()) {
                        log.warn("[Evacuate] No suitable destination found for VM {} (id={})",
                                vm.getName(), vm.getId());
                        continue;
                    }

                    Server desServer = candidates.get(0);

                    // Optimistic resource pre-allocation on the destination
                    int allocated = serverRepository.allocateHoldingResources(
                            desServer.getId(),
                            vm.getVCpu(),
                            Float.valueOf(vm.getRam()),
                            Float.valueOf(vm.getRootDisk())
                    );

                    if (allocated == 0) {
                        log.warn("[Evacuate] Resource allocation race lost for VM {} on server {}; skipping",
                                vm.getName(), desServer.getName());
                        continue;
                    }

                    log.info("[Evacuate] Migrating VM {} → {} (cpu={}, ram={} GB, disk={} GB)",
                            vm.getName(), desServer.getName(),
                            vm.getVCpu(), vm.getRam(), vm.getRootDisk());

                    virtualMachineService.evacuate(vm.getId(), downedServer.getId(), desServer.getId());

                } catch (Exception ex) {
                    log.error("[Evacuate] Failed to schedule migration for VM {} (id={}): {}",
                            vm.getName(), vm.getId(), ex.getMessage(), ex);
                }
            }
        }
    }

//    @Scheduled(fixedRate = 60000)
//    public void clean() {
//        List<Server> servers = serverRepository.findAllByKeyword(
//                ServerType.COMPUTE.getValue(),
//                null,
//                Status.ACTIVE.getValue()
//        );
//
//        for (Server server : servers) {
//            try {
//                // Get VM names from the compute server
//                List<String> instanceIds = getInstanceIds(server);
//
//                List<String> vms = virtualMachineRepository
//                        .findAllByServerId(server.getId())
//                        .stream().map(v -> v.getId())
//                        .toList();
//
//                // VM exists in DB but no longer exists on the compute server
//                String command = instanceIds.stream()
//                        .filter(id -> !vms.contains(id))
//                        .map(vmId -> {
//                            return String.format(
//                                    "virsh destroy %s > /dev/null 2>&1 || true; virsh undefine %s > /dev/null 2>&1;",
//                                    vmId,
//                                    vmId
//                            );
//                        })
//                        .collect(Collectors.joining("\n"));
//
//                if (!command.isEmpty()) {
//                    sshService.executeCommand(util.copy(server, Node.class), command);
//                }
//            } catch (Exception e) {
//                log.error(
//                        "Failed to clean VMs for compute server {}",
//                        server.getId(),
//                        e
//                );
//            }
//        }
//    }

    private List<String> getInstanceIds(Server server) {
        String command = "virsh list --all --name";

        String output = sshService.executeCommand(util.copy(server, Node.class), command);

        if (output == null || output.isBlank()) {
            return new ArrayList<>();
        }

        return output.lines()
                .map(String::trim)
                .filter(line -> !line.isEmpty())
                .toList();
    }


}
