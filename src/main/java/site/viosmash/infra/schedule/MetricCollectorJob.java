package site.viosmash.infra.schedule;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import site.viosmash.infra.agent.Node;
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

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class MetricCollectorJob {

    private final SshService sshService;

    private final VirtualMachineRepository virtualMachineRepository;

    private final ServerRepository serverRepository;

    private final Util util;

    private final MetricService metricService;

    private final Map<String, CpuSnapshot> VM_CPU_CACHE = new ConcurrentHashMap<>();

    private final Map<String, HostCpuSnapshot> hostCpuCache = new ConcurrentHashMap<>();

    @Scheduled(fixedDelay = 30_0000)
    public void collectVirtualMachine() {
        try {
            List<VirtualMachineResponse> vms = this.virtualMachineRepository.findAllByKeyword(Status.ACTIVE.getValue(), Status.ACTIVE.getValue());
            for (VirtualMachineResponse vm : vms) {
                String output = sshService.executeCommand(util.copy(vm.getComputeServer(), Node.class), "virsh domstats " + vm.getId());
                Metric metric = parseVmMetrics(vm.getId(), output);
                metricService.save(metric);
            }
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    @Scheduled(fixedDelay = 30_0000)
    public void collectServer() {
        List<Server> servers = this.serverRepository.findAllByKeyword(null, null, Status.ACTIVE.getValue());
        for (Server server : servers) {
            try {
                Metric metric = collectHostMetric(server);
                metricService.save(metric);
            } catch (Exception ex) {
                ex.printStackTrace();
            }
        }
    }

    private Metric collectHostMetric(Server server) {
        String key = server.getId() + "_" + server.getType();
        Node node = util.copy(server, Node.class);
        String output = sshService.executeCommand(node, "cat /proc/stat | head -n 1 && cat /proc/meminfo");
        String[] lines = output.split("\n");

        String cpuLine = lines[0];
        long memTotal = 0;
        long memAvailable = 0;

        for (String line : lines) {

            if (line.startsWith("MemTotal:")) {
                memTotal = Long.parseLong(line.replaceAll("\\D+", ""));
            }

            if (line.startsWith("MemAvailable:")) {
                memAvailable = Long.parseLong(line.replaceAll("\\D+", ""));
            }
        }

        double ramUsage = 0;

        if (memTotal > 0) {
            ramUsage = ((double) (memTotal - memAvailable) / memTotal) * 100;
        }

        double cpuUsage = calculateCpuUsage(key, cpuLine);

        Metric metric = new Metric();
        metric.setMachineId(server.getId());
        metric.setMachineType(MachineType.SERVER.getValue());
        metric.setCpuUsage(cpuUsage);
        metric.setRamUsage(ramUsage);

        metric.setCollectedAt(LocalDateTime.now());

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
        HostCpuSnapshot previous = hostCpuCache.get(nodeId);
        hostCpuCache.put(nodeId, current);

        if (previous == null) {
            return 0;
        }

        long totalDelta = current.getTotal() - previous.getTotal();
        long idleDelta = current.getIdle() - previous.getIdle();

        if (totalDelta <= 0) {
            return 0;
        }

        return ((double) (totalDelta - idleDelta) / totalDelta) * 100;
    }

    private double calculateCpuUsage(String vmId, long currentCpuTime, int vcpuCount) {

        long now = System.currentTimeMillis();
        CpuSnapshot previous = VM_CPU_CACHE.get(vmId);
        VM_CPU_CACHE.put(vmId, new CpuSnapshot(currentCpuTime, now));

        if (previous == null) {
            return 0;
        }

        long cpuDelta = currentCpuTime - previous.getCpuTime();
        long timeDeltaMs = now - previous.getTimestamp();

        if (cpuDelta <= 0 || timeDeltaMs <= 0) {
            return 0;
        }

        double cpuDeltaSeconds = cpuDelta / 1_000_000_000.0;
        double elapsedSeconds = timeDeltaMs / 1000.0;
        double usage = cpuDeltaSeconds / (elapsedSeconds * vcpuCount) * 100;

        return Math.min(usage, 100);
    }

    @Getter
    @AllArgsConstructor
    private class CpuSnapshot {

        private long cpuTime;
        private long timestamp;
    }

    @Getter
    @AllArgsConstructor
    public class HostCpuSnapshot {

        private long total;
        private long idle;
    }
}