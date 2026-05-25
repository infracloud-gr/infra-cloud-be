package site.viosmash.infra.dto.response;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
public class MetricsResponse {

    private List<MetricPoint> cpu;

    private List<MetricPoint> memory;

    private List<MetricPoint> disk;

    @Data
    @NoArgsConstructor
    public static class MetricPoint {

        private long timestamp;

        private double value;

        public MetricPoint(long timestamp, double value) {
            this.timestamp = timestamp;
            this.value = value;
        }
    }
}