package site.viosmash.infra.schedule;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import site.viosmash.infra.entity.AggregatedActivityStats;
import site.viosmash.infra.repository.ActivityLogRepository;
import site.viosmash.infra.repository.AggregatedActivityStatsRepository;

import java.time.LocalDate;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class ActivityLogAggregationJob {

    private final ActivityLogRepository activityLogRepository;
    private final AggregatedActivityStatsRepository statsRepository;

    @Scheduled(fixedRate = 300000) // Every 5 minutes (300,000 milliseconds)
    @Transactional
    public void aggregateLogs() {
        log.info("[ActivityLogAggregationJob] Starting scheduled log aggregation...");
        try {
            List<Object[]> aggregated = activityLogRepository.aggregateActivityLogs();
            
            for (Object[] row : aggregated) {
                java.sql.Date sqlDate = (java.sql.Date) row[0];
                LocalDate logDate = sqlDate.toLocalDate();
                int module = ((Number) row[1]).intValue();
                int action = ((Number) row[2]).intValue();
                long successCount = ((Number) row[3]).longValue();
                long failedCount = ((Number) row[4]).longValue();

                AggregatedActivityStats stats = statsRepository
                        .findByLogDateAndModuleAndAction(logDate, module, action)
                        .orElseGet(() -> AggregatedActivityStats.builder()
                                .logDate(logDate)
                                .module(module)
                                .action(action)
                                .build());

                stats.setSuccessCount(successCount);
                stats.setFailedCount(failedCount);
                statsRepository.save(stats);
            }
            log.info("[ActivityLogAggregationJob] Log aggregation completed successfully. Total groups aggregated: {}", aggregated.size());
        } catch (Exception e) {
            log.error("[ActivityLogAggregationJob] Error in log aggregation: {}", e.getMessage(), e);
        }
    }
}
