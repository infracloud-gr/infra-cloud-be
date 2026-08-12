package site.viosmash.infra.controller;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import site.viosmash.infra.dto.response.CommonResult;
import site.viosmash.infra.service.ReportService;

@RestController
@RequiredArgsConstructor
@FieldDefaults(makeFinal = true, level = AccessLevel.PRIVATE)
@RequestMapping("/api/report/v1")
public class ReportController {

    ReportService reportService;

    @GetMapping("/resource-allocation")
    public ResponseEntity<CommonResult<?>> getResourceAllocation() {
        return ResponseEntity.ok(CommonResult.success(reportService.getResourceAllocation()));
    }

    @GetMapping("/ticket-statistics")
    public ResponseEntity<CommonResult<?>> getTicketStatistics() {
        return ResponseEntity.ok(CommonResult.success(reportService.getTicketStatistics()));
    }

    @GetMapping("/usage-trends")
    public ResponseEntity<CommonResult<?>> getUsageTrends() {
        return ResponseEntity.ok(CommonResult.success(reportService.getUsageTrends()));
    }

    @GetMapping("/activity-heatmap")
    public ResponseEntity<CommonResult<?>> getActivityHeatmap(@RequestParam String month) {
        try {
            return ResponseEntity.ok(CommonResult.success(reportService.getActivityHeatmap(month)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(CommonResult.error(e.getMessage(), 400));
        }
    }
}
