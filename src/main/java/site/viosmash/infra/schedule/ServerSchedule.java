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
import site.viosmash.infra.dto.response.VirtualMachineResponse;
import site.viosmash.infra.entity.Server;
import site.viosmash.infra.entity.User;
import site.viosmash.infra.mq.event.VmMigrationEvent;
import site.viosmash.infra.repository.ServerRepository;
import site.viosmash.infra.repository.UserRepository;
import site.viosmash.infra.repository.VirtualMachineRepository;
import site.viosmash.infra.service.NotificationService;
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
    UserRepository userRepository;
    NotificationService notificationService;
    SshService sshService;
    VirtualMachineRepository virtualMachineRepository;

    @NonFinal
    @Resource
    RebalanceConfig rebalanceConfig;

    VirtualMachineService virtualMachineService;
    Util util;
    ApplicationContext context;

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
                int oldStatus = server.getStatus();
                int newStatus = sshService.isServerAlive(util.copy(server, Node.class), 1500);
                server.setStatus(newStatus);

                // Real System Alert Notification if server goes offline
                if (oldStatus != Status.FAILED.getValue() && newStatus == Status.FAILED.getValue()) {
                    notifyActiveUsers(
                            "Cảnh báo máy chủ ngắt kết nối",
                            "Máy chủ hạ tầng [" + server.getName() + "] (" + server.getIp() + ") không phản hồi kết nối SSH.",
                            "SYSTEM",
                            "error",
                            "/server"
                    );
                }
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

        if (!overloadedServers.isEmpty()) {
            log.info("Found {} overloaded and {} underloaded servers", overloadedServers.size(), underloadedServers.size());
            for (Server overloaded : overloadedServers) {
                // Real Operational Alert Notification for high CPU/RAM usage
                notifyActiveUsers(
                        "Cảnh báo quá tải tài nguyên máy chủ",
                        "Máy chủ [" + overloaded.getName() + "] có mức sử dụng tài nguyên vượt ngưỡng an toàn (CPU: " + overloaded.getCpuUsagePercent().intValue() + "%, RAM: " + overloaded.getRamUsagePercent().intValue() + "%).",
                        "SYSTEM",
                        "warning",
                        "/server"
                );
            }
        }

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
                .filter(server -> {
                    float availableRamGB = server.getRamRemaining();
                    float availableCpuCores = server.getCpuRemaining();
                    return availableRamGB >= vm.getRam() && availableCpuCores >= vm.getVCpu();
                })
                .findFirst()
                .orElse(null);
    }

    private void notifyActiveUsers(String title, String message, String category, String severity, String targetUrl) {
        try {
            List<User> users = userRepository.findAll();
            for (User user : users) {
                if (user.getStatus() == Status.ACTIVE.getValue()) {
                    notificationService.createNotification(
                            user.getId(),
                            title,
                            message,
                            category,
                            severity,
                            targetUrl,
                            null
                    );
                }
            }
        } catch (Exception e) {
            log.warn("Failed to dispatch system alert notification: {}", e.getMessage());
        }
    }
}