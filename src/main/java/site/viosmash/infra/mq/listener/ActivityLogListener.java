package site.viosmash.infra.mq.listener;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import site.viosmash.infra.entity.ActivityLog;
import site.viosmash.infra.mq.event.ActivityLogEvent;
import site.viosmash.infra.repository.ActivityLogRepository;
import site.viosmash.infra.service.NotificationService;
import site.viosmash.infra.util.Util;

@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Component
@Slf4j
public class ActivityLogListener {

    ActivityLogRepository logRepository;
    NotificationService notificationService;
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

            // Real-time Notification Generation from Real Infrastructure Operations
            createNotificationFromEvent(event);
        } catch (Exception e) {
            log.error("[ActivityLogListener] Error processing ActivityLogEvent: {}", e.getMessage(), e);
        }
    }

    private void createNotificationFromEvent(ActivityLogEvent event) {
        if (event.getCreatedUser() == null || event.getCreatedUser().isBlank()) {
            return;
        }

        String category;
        String targetUrl;
        switch (event.getModule()) {
            case 1, 11 -> { // VIRTUAL_MACHINE, FLAVOR
                category = "COMPUTE";
                targetUrl = "/virtual-machine";
            }
            case 3 -> { // VOLUME
                category = "STORAGE";
                targetUrl = "/volume";
            }
            case 6, 7, 8 -> { // FIREWALL, NETWORK, ROUTER
                category = "NETWORK";
                targetUrl = "/firewall";
            }
            case 10 -> { // TICKET
                category = "TICKET";
                targetUrl = "/ticket";
            }
            default -> {
                category = "SYSTEM";
                targetUrl = "/profile";
            }
        }

        boolean isFailed = event.getStatus() == -2;
        String severity;
        if (isFailed) {
            severity = "error";
        } else if (event.getAction() == 1) { // CREATE
            severity = "success";
        } else if (event.getAction() == 3 || event.getModule() == 6) { // DELETE or FIREWALL
            severity = "warning";
        } else {
            severity = "info";
        }

        String title = isFailed ? "Thất bại: " + event.getDescription() : event.getDescription();
        String message = event.getErrorMessage() != null
                ? "Chi tiết lỗi: " + event.getErrorMessage()
                : "Hành động đã được hệ thống thực thi và lưu trữ thành công.";

        try {
            notificationService.createNotification(
                    event.getCreatedUser(),
                    title,
                    message,
                    category,
                    severity,
                    targetUrl,
                    null
            );
            log.info("[ActivityLogListener] Generated real notification for user {}: {}", event.getCreatedUser(), title);
        } catch (Exception e) {
            log.error("[ActivityLogListener] Failed to generate notification: {}", e.getMessage());
        }
    }
}
