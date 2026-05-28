package site.viosmash.infra.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import site.viosmash.infra.dto.response.MetricsResponse;
import site.viosmash.infra.service.MetricsService;

@RestController
@RequestMapping("/api/metrics")
public class MetricsController {

    @Autowired
    private MetricsService service;

    @GetMapping("/v1/vm/{vmId}")
    public MetricsResponse metrics(@PathVariable("vmId") String vmId) throws Exception {
        return service.getMetrics(vmId);
    }
}