package site.viosmash.infra.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "schedule.server.rebalance")
@Data
public class RebalanceConfig {

    private boolean enabled = true;

    private int internalMilliseconds = 5 * 1000 * 60;

    private int maxMigrationsPerCycle = 3;

    private double ramMaxThreshold;

    private double cpuMaxThreshold;

    private double ramMinThreshold;

    private double cpuMinThreshold;

    private double diskMaxThreshold;
}