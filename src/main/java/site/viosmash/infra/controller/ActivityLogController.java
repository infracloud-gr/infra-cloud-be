package site.viosmash.infra.controller;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import site.viosmash.infra.dto.response.CommonResult;
import site.viosmash.infra.service.ActivityLogService;

@RestController
@RequestMapping("/api/activity-log")
@RequiredArgsConstructor
@FieldDefaults(makeFinal = true, level = AccessLevel.PRIVATE)
public class ActivityLogController {

    ActivityLogService activityLogService;

    @GetMapping("/v1")
    public ResponseEntity<CommonResult<?>> getList(
            @PageableDefault() Pageable pageable,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer action,
            @RequestParam(required = false) Integer module,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        
        java.time.LocalDateTime start = null;
        java.time.LocalDateTime end = null;
        
        if (startDate != null && !startDate.isBlank()) {
            try {
                start = java.time.LocalDate.parse(startDate).atStartOfDay();
            } catch (Exception ignored) {}
        }
        if (endDate != null && !endDate.isBlank()) {
            try {
                end = java.time.LocalDate.parse(endDate).atTime(java.time.LocalTime.MAX);
            } catch (Exception ignored) {}
        }

        return ResponseEntity.ok(CommonResult.success(
                activityLogService.getList(pageable, keyword, action, module, status, start, end)
        ));
    }

    @GetMapping("/v1/my-logs")
    public ResponseEntity<CommonResult<?>> getMyActivityLogs(
            @PageableDefault() Pageable pageable,
            @RequestParam(required = false) Integer action,
            @RequestParam(required = false) Integer module,
            @RequestParam(required = false) Integer status) {
        return ResponseEntity.ok(CommonResult.success(
                activityLogService.getMyActivityLogs(pageable, action, module, status)
        ));
    }
}
