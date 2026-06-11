package site.viosmash.infra.service;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import site.viosmash.infra.entity.Metric;
import site.viosmash.infra.repository.MetricRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class MetricService {

    MetricRepository metricRepository;

    SseService sseService;

    public List<Metric> getList(Integer machineType, String machineId, String range) {
        if (range != null && range.isEmpty()) {
            range = null;
        }

        return null;
    }

    public void save(Metric metric) {
        this.metricRepository.save(metric);
        try {
            sseService.sendEvent(metric.getMachineId(), metric);
        } catch (Exception e) {
            log.warn("Couldn't find the event name for sse: " + metric.getMachineId());
        }
    }
}
