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
import site.viosmash.infra.service.DashboardService;

@RestController
@RequiredArgsConstructor
@FieldDefaults(makeFinal = true, level = AccessLevel.PRIVATE)
@RequestMapping("/api/dashboard")
public class DashboardController {

    DashboardService dashboardService;

    @GetMapping("/v1/statistic-count")
    public ResponseEntity<CommonResult<?>> statisticCount() {
        return ResponseEntity.ok(CommonResult.success(dashboardService.getStatistic()));
    }

    @GetMapping("/v1/statistic-vm-by-year")
    public ResponseEntity<CommonResult<?>> statisticVmByYear(@RequestParam Integer year) {
        return ResponseEntity.ok(CommonResult.success(dashboardService.getVmCreatedByMonth(year)));
    }
}
