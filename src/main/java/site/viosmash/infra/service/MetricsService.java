package site.viosmash.infra.service;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import site.viosmash.infra.dto.request.PortForwardingRequest;
import site.viosmash.infra.dto.response.MetricsResponse;
import site.viosmash.infra.entity.Port;
import site.viosmash.infra.entity.PortForwarding;
import site.viosmash.infra.entity.Router;
import site.viosmash.infra.entity.VirtualMachine;
import site.viosmash.infra.repository.PortForwardingRepository;
import site.viosmash.infra.util.enums.Constant;
import site.viosmash.infra.util.enums.DeviceType;
import site.viosmash.infra.util.enums.PortType;
import site.viosmash.infra.util.enums.Status;

import java.util.ArrayList;
import java.util.List;

@Service
public class MetricsService {

    @Autowired
    private PrometheusService prometheus;

    @Autowired
    private PortForwardingService portForwardingService;

    public MetricsResponse getMetrics(String vmId) throws Exception {
        VirtualMachine virtualMachine = portForwardingService.getVirtualMachineRepository()
                .findByIdAndStatus(vmId, Status.ACTIVE.getValue())
                .orElse(null);

        if (virtualMachine == null) return new MetricsResponse();

        PortForwarding portForwarding = this.portForwardingService.getPortForwardingRepository().findOneByKeyword(
                null, null, vmId, Constant.NODE_EXPORTER_PORT
        ).orElse(null);

        if (portForwarding == null) {
            PortForwardingRequest request = new PortForwardingRequest();
            request.setServerPort(111);
            request.setVmId(vmId);
            request.setVmPort(Constant.NODE_EXPORTER_PORT);
            request.setStatus(Status.HIDDEN.getValue());
            portForwarding = portForwardingService.create(request);
        }

        Router router = portForwardingService.getRouterRepository()
                .findBySubnetId(virtualMachine.getSubnetId())
                .orElseThrow(() -> new IllegalArgumentException("not found router by subnet id: " + virtualMachine.getSubnetId()));

        Port port = portForwardingService.getPortRepository().findOneByKeyword(
                        null, null, null, null,
                        DeviceType.ROUTER.getValue(), router.getId(), PortType.NAT.getValue())
                .orElseThrow(() -> new IllegalArgumentException("Nat chưa được cài đặt, vui lòng cài đặt trước"));

        String host = String.format("%s:%d", port.getIp(), portForwarding.getServerPort());

        String cpuQuery = "100 - (avg by(instance)(rate(node_cpu_seconds_total{mode=\"idle\"}[1m])) * 100)";
        String memoryQuery = "((node_memory_MemTotal_bytes - node_memory_MemAvailable_bytes) / node_memory_MemTotal_bytes) * 100";
        String diskQuery = "((node_filesystem_size_bytes{mountpoint=\"/\"} - node_filesystem_free_bytes{mountpoint=\"/\"}) / node_filesystem_size_bytes{mountpoint=\"/\"}) * 100";

        JsonNode cpu = prometheus.queryRange(cpuQuery, host);
        JsonNode memory = prometheus.queryRange(memoryQuery, host);
        JsonNode disk = prometheus.queryRange(diskQuery, host);

        MetricsResponse response = new MetricsResponse();
        response.setCpu(parse(cpu));
        response.setMemory(parse(memory));
        response.setDisk(parse(disk));

        return response;
    }

    private List<MetricsResponse.MetricPoint> parse(JsonNode root) {
        List<MetricsResponse.MetricPoint> list = new ArrayList<>();
        JsonNode values = root.path("data").path("result").get(0).path("values");
        for (JsonNode v : values) {
            long timestamp = v.get(0).asLong();
            double value = Double.parseDouble(v.get(1).asText());
            list.add(new MetricsResponse.MetricPoint(timestamp, value));
        }

        return list;
    }
}