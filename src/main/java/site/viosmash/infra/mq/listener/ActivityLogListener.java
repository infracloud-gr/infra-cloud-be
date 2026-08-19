package site.viosmash.infra.mq.listener;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import site.viosmash.infra.entity.ActivityLog;
import site.viosmash.infra.mq.event.ActivityLogEvent;
import site.viosmash.infra.repository.ActivityLogRepository;
import site.viosmash.infra.util.Util;

import lombok.extern.slf4j.Slf4j;

@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Component
@Slf4j
public class ActivityLogListener {

    ActivityLogRepository logRepository;

    Util util;

    @Async("logActivityExecutor")
    @EventListener
    public void listen(ActivityLogEvent event) {
        try {
            ActivityLog logEntity = util.copy(event, ActivityLog.class);
            if (event.getCreatedUser() != null) {
                logEntity.setCreatedUser(event.getCreatedUser());
            }
            if (event.getPayloadBefore() != null) {
                logEntity.setPayloadBefore(event.getPayloadBefore());
            }
            if (event.getPayloadAfter() != null) {
                logEntity.setPayloadAfter(event.getPayloadAfter());
            }
            ActivityLog saved = logRepository.save(logEntity);
            log.info("[ActivityLogListener] Successfully saved ActivityLog: id={}, user={}, module={}, action={}",
                    saved.getId(), saved.getCreatedUser(), saved.getModule(), saved.getAction());
        } catch (Exception e) {
            log.error("[ActivityLogListener] Error saving ActivityLogEvent: {}", e.getMessage(), e);
        }
    }
}
