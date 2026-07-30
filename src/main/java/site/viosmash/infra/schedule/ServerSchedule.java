package site.viosmash.infra.schedule;

import jakarta.annotation.Resource;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationContext;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import site.viosmash.infra.agent.Node;
import site.viosmash.infra.config.RebalanceConfig;
import site.viosmash.infra.dto.response.PortResponse;
import site.viosmash.infra.dto.response.VirtualMachineResponse;
import site.viosmash.infra.entity.Server;
import site.viosmash.infra.mq.event.ServerRunningEvent;
import site.viosmash.infra.mq.event.VmMigrationEvent;
import site.viosmash.infra.repository.PortRepository;
import site.viosmash.infra.repository.ServerRepository;
import site.viosmash.infra.repository.VirtualMachineRepository;
import site.viosmash.infra.service.SshService;
import site.viosmash.infra.service.VirtualMachineService;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.DeviceType;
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

    PortRepository portApi;

    VirtualMachineService virtualMachineService;

    @NonFinal
    @Resource
    RebalanceConfig rebalanceConfig;

    Util util;

    ApplicationContext context;

    @Scheduled(fixedRateString = "${schedule.server.fixed-rate}")
    public void checkVlanPort() {
        List<VirtualMachineResponse> vms = virtualMachineRepository.findAllByKeyword(
                Status.ACTIVE.getValue(),
                Status.ACTIVE.getValue(),
                null
        );
        for (VirtualMachineResponse vm : vms) {
            if (vm.getComputeServer().getStatus() == Status.INACTIVE.getValue()) return;
            List<PortResponse> ports = portApi.findAllByKeyword(vm.getId(), DeviceType.VM_INSTANCE.getValue(), null);
            for (PortResponse port : ports) {
                sshService.executeCommand(
                        util.copy(vm.getComputeServer(), Node.class),
                        String.format("""
                                        OVS_PORT_NAME=$(sudo virsh domiflist %s | awk -v mac="%s" '$5==mac {print $1}')
                                        
                                        if [ -n "$OVS_PORT_NAME" ]; then
                                            CURRENT_TAG=$(sudo ovs-vsctl get port "$OVS_PORT_NAME" tag 2>/dev/null)
                                        
                                            if [ "$CURRENT_TAG" != "%d" ]; then
                                                sudo ovs-vsctl set port "$OVS_PORT_NAME" tag=%d
                                            fi
                                        fi
                                        """,
                                vm.getId(),
                                port.getMacAddress(),
                                port.getVlanId(),
                                port.getVlanId()
                        )
                );
            }
        }
    }

    @Scheduled(fixedRateString = "${schedule.server.fixed-rate}")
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

    @Scheduled(fixedRate = 60000)
    public void checkServerHealth() {
        List<Server> servers = serverRepository.findAllByKeyword(
                null, null, null
        );
        if (CollectionUtils.isEmpty(servers)) return;

        for (Server server : servers) {
            if (server.getStatus() != Status.DELETED.getValue()) {
                int status = sshService.isServerAlive(util.copy(server, Node.class), 1500);

                if (status == Status.ACTIVE.getValue() && server.getStatus() == Status.INACTIVE.getValue()) {
                    ServerRunningEvent event = ServerRunningEvent.builder().serverId(server.getId()).build();
                    context.publishEvent(event);
                    server.setIsRestored(true);
                }
                server.setStatus(status);
            }
        }
        this.serverRepository.saveAll(servers);
    }

    @Scheduled(fixedDelayString = "${schedule.server.rebalance.interval-milliseconds}", initialDelay = 300000)
    @Transactional
    public void loadBalance() {
        if (!rebalanceConfig.isEnabled()) {
            return;
        }

        List<Server> servers = serverRepository.findAllByKeyword(ServerType.COMPUTE.getValue(), null, Status.ACTIVE.getValue());

        if (servers.size() < 2) {
            log.info("Not enough servers for load balancing. Minimum 2 required.");
            return;
        }

        List<Server> overloadedServers = new ArrayList<>();
        List<Server> underloadedServers = new ArrayList<>();

        for (Server server : servers) {
            if (server.getRamUsagePercent() >= rebalanceConfig.getRamMaxThreshold()
                    || server.getCpuUsagePercent() >= rebalanceConfig.getCpuMaxThreshold()) {
                overloadedServers.add(server);
            } else if (server.getRamUsagePercent() <= rebalanceConfig.getRamMinThreshold()
                    && server.getCpuUsagePercent() <= rebalanceConfig.getCpuMinThreshold()) {
                underloadedServers.add(server);
            }
        }

        log.info("Found {} overloaded and {} underloaded servers", overloadedServers.size(), underloadedServers.size());
        overloadedServers.sort((s1, s2) -> {
            double util1 = (s1.getCpuUsagePercent() + s1.getRamUsagePercent()) / 2.0;
            double util2 = (s2.getCpuUsagePercent() + s2.getRamUsagePercent()) / 2.0;
            return Double.compare(util2, util1);
        });

        underloadedServers.sort((s1, s2) -> {
            double util1 = (s1.getCpuUsagePercent() + s1.getRamUsagePercent()) / 2.0;
            double util2 = (s2.getCpuUsagePercent() + s2.getRamUsagePercent()) / 2.0;
            return Double.compare(util1, util2);
        });

        int migrationCount = 0;
        int maxMigrations = rebalanceConfig.getMaxMigrationsPerCycle();

        // Try to migrate VMs from overloaded to underloaded servers
        for (Server overloadedServer : overloadedServers) {
            if (migrationCount >= maxMigrations) {
                log.info("Reached maximum migrations per cycle: {}", maxMigrations);
                break;
            }

            List<VirtualMachineResponse> vmsToMigrate = virtualMachineRepository
                    .findAllByKeyword(Status.ACTIVE.getValue(), null, overloadedServer.getId())
                    .stream()
                    .sorted((vm1, vm2) -> {
                        long usage1 = vm1.getRam().longValue() + vm1.getVCpu();
                        long usage2 = vm2.getRam().longValue() + vm2.getVCpu();
                        return Long.compare(usage1, usage2);
                    })
                    .collect(Collectors.toList());

            for (VirtualMachineResponse vm : vmsToMigrate) {
                if (migrationCount >= maxMigrations) break;

                if (overloadedServer.getRamUsagePercent() < 75 && overloadedServer.getCpuUsagePercent() < 75) {
                    break;
                }

                Server targetServer = findBestTargetServer(vm, underloadedServers);
                if (targetServer != null) {
                    try {
                        log.info("Migrating VM {} from {} to {} (CPU: {}%->{}%, RAM: {}%->{}%)",
                                vm.getName(),
                                overloadedServer.getName(),
                                targetServer.getName(),
                                overloadedServer.getCpuUsagePercent(),
                                targetServer.getCpuUsagePercent(),
                                overloadedServer.getRamUsagePercent(),
                                targetServer.getRamUsagePercent()
                        );

                        migrationCount++;

                        VmMigrationEvent event = new VmMigrationEvent();
                        event.setDesServerId(targetServer.getId());
                        event.setCurServerId(overloadedServer.getId());
                        event.setVmId(vm.getId());

                        context.publishEvent(event);
                    } catch (Exception e) {
                        log.error("Failed to migrate VM {}: {}", vm.getName(), e.getMessage());
                    }
                }
            }
        }

        log.info("Load balancing completed. Migrated {} VMs", migrationCount);
    }

    private Server findBestTargetServer(VirtualMachineResponse vm, List<Server> candidateServers) {
        return candidateServers.stream()
                .filter(server -> canHostFitVM(server, vm))
                .filter(server -> {
                    double estimatedCpu = ((double) (server.getUsedCpu() + vm.getVCpu()) / server.getCpu()) * 100;
                    double estimatedRam = ((double) (server.getUsedRam() + vm.getRam()) / server.getRam()) * 100;
                    return estimatedCpu < rebalanceConfig.getCpuMaxThreshold() && estimatedRam < rebalanceConfig.getRamMaxThreshold();
                })
                .min((s1, s2) -> {
                    double score1 = calculatePostMigrationScore(s1, vm);
                    double score2 = calculatePostMigrationScore(s2, vm);
                    return Double.compare(score1, score2);
                })
                .orElse(null);
    }

    private boolean canHostFitVM(Server server, VirtualMachineResponse vm) {
        double freeMemory = server.getRam() - server.getUsedRam();
        int freeCpu = server.getCpu() - server.getUsedCpu();
        double freeDisk = server.getRootDisk() - server.getUsedDisk();

        return freeMemory >= vm.getRam() && freeCpu >= vm.getVCpu() && freeDisk >= vm.getRootDisk();
    }

    private double calculatePostMigrationScore(Server server, VirtualMachineResponse vm) {
        double estimatedCpu = ((double) (server.getUsedCpu() + vm.getVCpu()) / server.getCpu()) * 100;
        double estimatedRam = ((double) (server.getUsedRam() + vm.getRam()) / server.getRam()) * 100;

        return (estimatedCpu * 0.4 + estimatedRam * 0.4) / 100.0;
    }

//    @Scheduled(fixedRateString = "${schedule.server.hard-migrate.fixed-rate}")
//    public void checkServerThenMigrateVm() {
//        List<Server> servers = this.serverRepository.findAllByKeyword(
//                ServerType.COMPUTE.getValue(),
//                null,
//                null
//        );
//
//        boolean containsValidServer = servers.stream().anyMatch(server -> {
//            return server.getStatus() == 1 || server.getRamUsagePercent() < rebalanceConfig.getRamMaxThreshold() || server.getCpuUsagePercent() < rebalanceConfig.getCpuMaxThreshold();
//        });
//
//        for (Server server : servers) {
//            if (containsValidServer) {
//                List<VirtualMachineResponse> vms = this.virtualMachineRepository.findAllByKeyword(null, null, server.getId());
//                for (VirtualMachineResponse vm : vms) {
//                    virtualMachineService.recreate(vm.getId());
//                }
//            }
//        }
//    }
}