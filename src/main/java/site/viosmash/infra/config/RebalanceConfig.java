package site.viosmash.infra.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "schedule.server.rebalance")
@Data
public class RebalanceConfig {

    private boolean enabled = true;

    private int internalMilliseconds = 5 * 1000 * 60;

    private int maxMigrationsPerCycle = 3;

    private int ramMaxThreshold;

    private int cpuMaxThreshold;

    private int ramMinThreshold;

    private int cpuMinThreshold;

    private int diskMaxThreshold;
}