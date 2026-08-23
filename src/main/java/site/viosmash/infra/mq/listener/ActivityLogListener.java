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

@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Component
public class ActivityLogListener {

    ActivityLogRepository logRepository;

    Util util;

    @Async("logActivityExecutor")
    @EventListener
    public void listen(ActivityLogEvent event) {
        logRepository.save(util.copy(event, ActivityLog.class));
    }
}
