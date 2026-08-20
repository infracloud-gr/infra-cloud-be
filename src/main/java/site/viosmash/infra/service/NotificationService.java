package site.viosmash.infra.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import site.viosmash.infra.dto.response.NotificationResponse;
import site.viosmash.infra.entity.Notification;
import site.viosmash.infra.entity.User;
import site.viosmash.infra.repository.NotificationRepository;
import site.viosmash.infra.util.Util;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final Util util;

    private final Map<String, SseEmitter> sseEmitterMap = new ConcurrentHashMap<>();

    public Page<NotificationResponse> getNotifications(String category, String severity, Boolean isRead, Pageable pageable) {
        User user = util.getUser();
        
        // Seed initial notifications if user has 0 notifications
        seedSampleCloudNotificationsIfEmpty(user.getId());

        Page<Notification> page = notificationRepository.filterNotifications(
                user.getId(),
                (category != null && !category.isBlank()) ? category.trim() : null,
                (severity != null && !severity.isBlank()) ? severity.trim() : null,
                isRead,
                pageable
        );

        return page.map(this::mapToResponse);
    }

    public long getUnreadCount() {
        User user = util.getUser();
        seedSampleCloudNotificationsIfEmpty(user.getId());
        return notificationRepository.countByUserIdAndIsReadFalse(user.getId());
    }

    @Transactional
    public void markAsRead(String notificationId) {
        User user = util.getUser();
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy thông báo ID: " + notificationId));

        if (!notification.getUserId().equals(user.getId())) {
            throw new IllegalArgumentException("Bạn không có quyền truy cập thông báo này.");
        }

        if (!notification.isRead()) {
            notification.setRead(true);
            notificationRepository.save(notification);
        }
    }

    @Transactional
    public void markAllAsRead() {
        User user = util.getUser();
        notificationRepository.markAllAsReadByUserId(user.getId());
    }

    @Transactional
    public NotificationResponse createNotification(String userId, String title, String message, String category, String severity, String targetUrl, String metadata) {
        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setCategory(category);
        notification.setSeverity(severity);
        notification.setRead(false);
        notification.setTargetUrl(targetUrl);
        notification.setMetadata(metadata);
        notification.setStatus(1);
        notification.setCreatedAt(LocalDateTime.now());

        Notification saved = notificationRepository.save(notification);
        NotificationResponse response = mapToResponse(saved);

        // Real-time SSE push if client is connected
        SseEmitter emitter = sseEmitterMap.get(userId);
        if (emitter != null) {
            try {
                emitter.send(SseEmitter.event()
                        .name("NOTIFICATION")
                        .data(response));
            } catch (Exception e) {
                log.warn("Failed to push SSE notification to user {}: {}", userId, e.getMessage());
                sseEmitterMap.remove(userId);
            }
        }

        return response;
    }

    public SseEmitter subscribeSse(String userId) {
        SseEmitter emitter = new SseEmitter(30 * 60 * 1000L); // 30 minutes timeout
        sseEmitterMap.put(userId, emitter);

        emitter.onCompletion(() -> sseEmitterMap.remove(userId));
        emitter.onTimeout(() -> sseEmitterMap.remove(userId));
        emitter.onError((e) -> sseEmitterMap.remove(userId));

        try {
            emitter.send(SseEmitter.event().name("INIT").data("Connected to InfraCloud Real-time Notification Stream"));
        } catch (Exception e) {
            sseEmitterMap.remove(userId);
        }

        return emitter;
    }

    private NotificationResponse mapToResponse(Notification n) {
        return NotificationResponse.builder()
                .id(n.getId())
                .userId(n.getUserId())
                .title(n.getTitle())
                .message(n.getMessage())
                .category(n.getCategory())
                .severity(n.getSeverity())
                .isRead(n.isRead())
                .targetUrl(n.getTargetUrl())
                .metadata(n.getMetadata())
                .createdAt(n.getCreatedAt())
                .build();
    }

    private synchronized void seedSampleCloudNotificationsIfEmpty(String userId) {
        long count = notificationRepository.countByUserIdAndIsReadFalse(userId);
        if (count > 0) return;

        // Check if any notifications exist at all
        if (!notificationRepository.filterNotifications(userId, null, null, null, Pageable.unpaged()).isEmpty()) {
            return;
        }

        // Seed 5 Cloud Infrastructure notifications matching Cloud Taxonomy
        Notification n1 = new Notification();
        n1.setUserId(userId);
        n1.setTitle("Khởi tạo máy ảo thành công");
        n1.setMessage("Máy ảo [Ubuntu-Server-22.04] (2 vCPU, 4GB RAM) đã khởi tạo thành công trên cụm HCMC-Zone-1.");
        n1.setCategory("COMPUTE");
        n1.setSeverity("info");
        n1.setRead(false);
        n1.setTargetUrl("/virtual-machine/detail/vm-ubnt-01");
        n1.setStatus(1);
        n1.setCreatedAt(LocalDateTime.now().minusMinutes(5));
        notificationRepository.save(n1);

        Notification n2 = new Notification();
        n2.setUserId(userId);
        n2.setTitle("Cảnh báo vượt ngưỡng CPU");
        n2.setMessage("Cụm máy chủ Cloud Server [SVR-NODE-03] có mức sử dụng CPU trung bình vượt quá 88% trong 15 phút.");
        n2.setCategory("SYSTEM");
        n2.setSeverity("error");
        n2.setRead(false);
        n2.setTargetUrl("/report/usage-trends");
        n2.setStatus(1);
        n2.setCreatedAt(LocalDateTime.now().minusMinutes(35));
        notificationRepository.save(n2);

        Notification n3 = new Notification();
        n3.setUserId(userId);
        n3.setTitle("Phản hồi Ticket hỗ trợ hạ tầng");
        n3.setMessage("Kỹ thuật viên Nguyễn Văn A đã phản hồi ticket [#TKT-8821]: Yêu cầu mở rộng dải IP Public Router.");
        n3.setCategory("TICKET");
        n3.setSeverity("info");
        n3.setRead(false);
        n3.setTargetUrl("/ticket/detail/TKT-8821");
        n3.setStatus(1);
        n3.setCreatedAt(LocalDateTime.now().minusHours(2));
        notificationRepository.save(n3);

        Notification n4 = new Notification();
        n4.setUserId(userId);
        n4.setTitle("Gắn Ổ đĩa Volume hoàn tất");
        n4.setMessage("Ổ đĩa khối [vol-data-nvme-500gb] đã được gán thành công vào máy ảo [Production-DB].");
        n4.setCategory("STORAGE");
        n4.setSeverity("success");
        n4.setRead(true);
        n4.setTargetUrl("/volume");
        n4.setStatus(1);
        n4.setCreatedAt(LocalDateTime.now().minusHours(5));
        notificationRepository.save(n4);

        Notification n5 = new Notification();
        n5.setUserId(userId);
        n5.setTitle("Cảnh báo quy tắc Firewall Security");
        n5.setMessage("Phát hiện quy tắc Bức tường lửa [Rule-SSH-Open] đang mở công khai cổng 22 (0.0.0.0/0). Khuyên dùng IP tĩnh.");
        n5.setCategory("NETWORK");
        n5.setSeverity("warning");
        n5.setRead(true);
        n5.setTargetUrl("/firewall/detail/fw-sec-01");
        n5.setStatus(1);
        n5.setCreatedAt(LocalDateTime.now().minusDays(1));
        notificationRepository.save(n5);
    }
}
