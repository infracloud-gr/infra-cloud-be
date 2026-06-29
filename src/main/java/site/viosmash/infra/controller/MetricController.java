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
import site.viosmash.infra.entity.Metric;
import site.viosmash.infra.service.MetricService;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/metric")
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class MetricController {

    MetricService metricService;

    @GetMapping("/v1")
    public ResponseEntity<CommonResult<List<Metric>>> getList(@PageableDefault() Pageable pageable,
                                                              @RequestParam String machineId,
                                                              @RequestParam Integer machineType) {
        return ResponseEntity.ok(CommonResult.success(metricService.getList(pageable, machineType, machineId)));
    }
}

