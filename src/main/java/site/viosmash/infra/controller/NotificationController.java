package site.viosmash.infra.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import site.viosmash.infra.dto.response.CommonResult;
import site.viosmash.infra.service.NotificationService;
import site.viosmash.infra.util.Util;

@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;
    private final Util util;

    @GetMapping
    public ResponseEntity<CommonResult<?>> getNotifications(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) Boolean isRead,
            @PageableDefault(size = 10) Pageable pageable
    ) {
        return ResponseEntity.ok(CommonResult.success(
                notificationService.getNotifications(category, severity, isRead, pageable)
        ));
    }

    @GetMapping("/unread-count")
    public ResponseEntity<CommonResult<?>> getUnreadCount() {
        return ResponseEntity.ok(CommonResult.success(
                notificationService.getUnreadCount()
        ));
    }

    @PatchMapping("/{id}/read")
    public ResponseEntity<CommonResult<?>> markAsRead(@PathVariable("id") String id) {
        notificationService.markAsRead(id);
        return ResponseEntity.ok(CommonResult.success(null));
    }

    @PatchMapping("/read-all")
    public ResponseEntity<CommonResult<?>> markAllAsRead() {
        notificationService.markAllAsRead();
        return ResponseEntity.ok(CommonResult.success(null));
    }

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamNotifications() {
        String userId = util.getUser().getId();
        return notificationService.subscribeSse(userId);
    }
}
