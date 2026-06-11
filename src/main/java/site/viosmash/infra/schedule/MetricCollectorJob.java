package site.viosmash.infra.schedule;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import site.viosmash.infra.agent.Node;
import site.viosmash.infra.dto.response.VirtualMachineResponse;
import site.viosmash.infra.entity.Metric;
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
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class MetricCollectorJob {

    private final SshService sshService;

    private final VirtualMachineRepository virtualMachineRepository;

    private final Util util;

    private final MetricService metricService;

    @Scheduled(fixedDelay = 10000)
    public void collectVirtualMachine() {
        try {
            List<VirtualMachineResponse> vms = this.virtualMachineRepository.findAllByKeyword(Status.ACTIVE.getValue(), Status.ACTIVE.getValue());
            for (VirtualMachineResponse vm : vms) {
                String output = sshService.executeCommand(util.copy(vm, Node.class), "virsh domstats " + vm.getId());
                Metric metric = parseVmMetrics(output);
                metricService.save(metric);
            }
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

//    @Scheduled(fixedDelay = 10000)
//    public void collectServer() {
//        try {
//
//            String output = sshService.executeCommand(null, "virsh domstats ");
//            Metric metric = parseVmMetrics(output);
//            metricService.save(metric);
//
//        } catch (Exception ex) {
//
//            ex.printStackTrace();
//        }
//    }

    private Metric parseVmMetrics(String output) {

        Map<String, String> map = Arrays.stream(output.split("\n"))
                .filter(v -> v.contains("="))
                .map(v -> v.split("="))
                .collect(Collectors.toMap(
                        a -> a[0],
                        a -> a[1]
                ));

        long actual = Long.parseLong(map.getOrDefault("balloon.current", "0"));
        long unused = Long.parseLong(map.getOrDefault("balloon.unused", "0"));

        double ramUsage = actual == 0 ? 0 : ((double) (actual - unused) / actual) * 100;

        Metric metric = new Metric();

        metric.setMachineId("");
        metric.setMachineType(MachineType.VM.getValue());
        metric.setRamUsage(ramUsage);
        metric.setCollectedAt(LocalDateTime.now());

        return metric;
    }
}