package site.viosmash.infra.schedule;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import site.viosmash.infra.agent.Node;
import site.viosmash.infra.config.RebalanceConfig;
import site.viosmash.infra.dto.response.VirtualMachineResponse;
import site.viosmash.infra.entity.Metric;
import site.viosmash.infra.entity.Server;
import site.viosmash.infra.repository.ServerRepository;
import site.viosmash.infra.repository.VirtualMachineRepository;
import site.viosmash.infra.service.MetricService;
import site.viosmash.infra.service.SshService;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.MachineType;
import site.viosmash.infra.util.enums.Status;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class MetricCollectorJob {

    private final SshService sshService;

    private final VirtualMachineRepository virtualMachineRepository;

    private final ServerRepository serverRepository;

    private final Util util;

    private final MetricService metricService;

    private final ObjectMapper objectMapper;

    private final CacheCpuSnapshot CACHE_CPU_SNAPSHOT = new CacheCpuSnapshot();

    private final RebalanceConfig config;

    @Scheduled(fixedDelay = 60_000)
    public void collectVirtualMachine() {
        try {
            List<VirtualMachineResponse> vms = this.virtualMachineRepository.findAllByKeyword(Status.ACTIVE.getValue(), Status.ACTIVE.getValue(), null);
            for (VirtualMachineResponse vm : vms) {
                String output = sshService.executeCommand(util.copy(vm.getComputeServer(), Node.class), "virsh domstats " + vm.getId());
                Metric metric = parseVmMetrics(vm.getId(), output);
                metricService.save(metric);
            }
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    @Scheduled(fixedDelay = 60_000)
    public void collectServer() {
        List<Server> servers = this.serverRepository.findAllByKeyword(null, null, Status.ACTIVE.getValue());
        for (Server server : servers) {
            try {
                Metric metric = collectHostMetric(server);
                metricService.save(metric);

                server.setCpuUsagePercent(metric.getCpuUsage());
                server.setRamUsagePercent(metric.getRamUsage());
            } catch (Exception ex) {
                ex.printStackTrace();
            }
        }

        serverRepository.saveAll(servers);
    }

    private Metric collectHostMetric(Server server) throws IOException {
        String key = server.getId() + "_" + server.getType();
        Node node = util.copy(server, Node.class);

        String cmd = String.join(" && ",
                "cat /proc/stat | head -n1",
                "grep -E 'MemTotal|MemAvailable' /proc/meminfo",
                "echo '__CEPH__'",
                "ceph df -f json"
        );

        String output = sshService.executeCommand(node, cmd);

        String[] parts = output.split("__CEPH__", 2);

        // Parse CPU + RAM
        String[] hostLines = parts[0].split("\\R");

        String cpuLine = hostLines[0];
        long memTotal = 0;
        long memAvailable = 0;

        for (String line : hostLines) {
            if (line.startsWith("MemTotal:")) {
                memTotal = Long.parseLong(line.replaceAll("\\D+", ""));
            } else if (line.startsWith("MemAvailable:")) {
                memAvailable = Long.parseLong(line.replaceAll("\\D+", ""));
            }
        }

        double ramUsage = memTotal > 0
                ? (memTotal - memAvailable) * 100.0 / memTotal
                : 0;

        // Parse Ceph JSON
        double diskUsage = 0;
        if (parts.length > 1) {
            ObjectMapper mapper = new ObjectMapper();
            JsonNode stats = mapper.readTree(parts[1]).path("stats");

            long total = stats.path("total_bytes").asLong();
            long used = stats.path("total_used_raw_bytes").asLong();

            if (total > 0) {
                diskUsage = used * 100.0 / total;
            }
        }

        Metric metric = new Metric();
        metric.setMachineId(server.getId());
        metric.setMachineType(MachineType.SERVER.getValue());
        metric.setCpuUsage(calculateCpuUsage(key, cpuLine));
        metric.setRamUsage(ramUsage);
        metric.setCollectedAt(LocalDateTime.now());

        server.setDiskUsagePercent(diskUsage);
        return metric;
    }

    private Metric parseVmMetrics(String vmId, String output) {

        Map<String, String> map = Arrays.stream(output.split("\n"))
                .filter(v -> v.contains("="))
                .map(v -> v.trim().split("=", 2))
                .collect(Collectors.toMap(
                        a -> a[0],
                        a -> a[1]
                ));

        Metric metric = new Metric();

        long actual = Long.parseLong(map.getOrDefault("balloon.current", "0"));
        long unused = Long.parseLong(map.getOrDefault("balloon.unused", "0"));
        double ramUsage = 0;

        if (actual > 0) {
            ramUsage = ((double) (actual - unused) / actual) * 100;
        }

        long cpuTime = Long.parseLong(map.getOrDefault("cpu.time", "0"));
        int vcpuCount = Integer.parseInt(map.getOrDefault("vcpu.current", "1"));
        double cpuUsage = calculateCpuUsage(vmId, cpuTime, vcpuCount);

        metric.setMachineId(vmId);
        metric.setMachineType(MachineType.VM.getValue());
        metric.setCpuUsage(cpuUsage);
        metric.setRamUsage(ramUsage);
        metric.setCollectedAt(LocalDateTime.now());

        return metric;
    }

    private double calculateCpuUsage(String nodeId, String cpuLine) {

        String[] parts = cpuLine.trim().split("\\s+");

        long user = Long.parseLong(parts[1]);
        long nice = Long.parseLong(parts[2]);
        long system = Long.parseLong(parts[3]);
        long idle = Long.parseLong(parts[4]);
        long iowait = Long.parseLong(parts[5]);
        long irq = Long.parseLong(parts[6]);
        long softirq = Long.parseLong(parts[7]);

        long steal = 0;

        if (parts.length > 8) {
            steal = Long.parseLong(parts[8]);
        }

        long total = user + nice + system + idle + iowait + irq + softirq + steal;
        long idleTotal = idle + iowait;

        HostCpuSnapshot current = new HostCpuSnapshot(total, idleTotal);
        HostCpuSnapshot previous = CACHE_CPU_SNAPSHOT.hostCpuCache.get(nodeId);
        CACHE_CPU_SNAPSHOT.hostCpuCache.put(nodeId, current);

        if (previous == null) {
            return 0;
        }

        long totalDelta = current.total - previous.total;
        long idleDelta = current.idle - previous.idle;

        if (totalDelta <= 0) {
            return 0;
        }

        return ((double) (totalDelta - idleDelta) / totalDelta) * 100;
    }

    private double calculateCpuUsage(String vmId, long currentCpuTime, int vcpuCount) {

        long now = System.currentTimeMillis();
        CpuSnapshot previous = CACHE_CPU_SNAPSHOT.vmCpuCache.get(vmId);
        CACHE_CPU_SNAPSHOT.vmCpuCache.put(vmId, new CpuSnapshot(currentCpuTime, now));

        if (previous == null) {
            return 0;
        }

        long cpuDelta = currentCpuTime - previous.cpuTime;
        long timeDeltaMs = now - previous.timestamp;

        if (cpuDelta <= 0 || timeDeltaMs <= 0) {
            return 0;
        }

        double cpuDeltaSeconds = cpuDelta / 1_000_000_000.0;
        double elapsedSeconds = timeDeltaMs / 1000.0;
        double usage = cpuDeltaSeconds / (elapsedSeconds * vcpuCount) * 100;

        return Math.min(usage, 100);
    }

    @AllArgsConstructor
    @NoArgsConstructor
    @Data
    public static class CpuSnapshot {
        private long cpuTime;
        private long timestamp;
    }

    @AllArgsConstructor
    @NoArgsConstructor
    @Data
    public static class HostCpuSnapshot {
        private long total;
        private long idle;
    }

    @NoArgsConstructor
    @AllArgsConstructor
    @Data
    public static class CacheCpuSnapshot {
        private Map<String, CpuSnapshot> vmCpuCache = new HashMap<>();
        private Map<String, HostCpuSnapshot> hostCpuCache = new HashMap<>();
    }

    @Scheduled(fixedDelay = 300_000)
    public void backup() {
        try {
            Path backupFile = Paths.get("backup", "cpu_cache_snapshot.json");
            Files.createDirectories(backupFile.getParent());
            objectMapper.writerWithDefaultPrettyPrinter()
                    .writeValue(backupFile.toFile(), CACHE_CPU_SNAPSHOT);

        } catch (IOException e) {
            log.warn("Failed to backup CPU cache", e);
        }
    }

    @PostConstruct
    public void restore() {
        Path backupFile = Paths.get("backup", "cpu_cache_snapshot.json");

        if (!Files.exists(backupFile)) {
            return;
        }

        try {
            CacheCpuSnapshot data = objectMapper.readValue(backupFile.toFile(), new TypeReference<CacheCpuSnapshot>() {
            });
            CACHE_CPU_SNAPSHOT.hostCpuCache = data.hostCpuCache;
            CACHE_CPU_SNAPSHOT.vmCpuCache = data.vmCpuCache;

        } catch (IOException e) {
            log.warn("Failed to restore CPU cache", e);
        }
    }
}