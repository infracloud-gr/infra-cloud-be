package site.viosmash.infra.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import site.viosmash.infra.dto.request.PortForwardingRequest;
import site.viosmash.infra.dto.response.CommonResult;
import site.viosmash.infra.service.PortForwardingService;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/port-forwarding")
public class PortForwardingController {

    private final PortForwardingService portForwardingService;

    @PostMapping("/v1")
    public ResponseEntity<CommonResult<?>> create(@RequestBody PortForwardingRequest req) {
        portForwardingService.create(req);
        return ResponseEntity.ok(CommonResult.success(null));
    }

    @GetMapping("/v1/vm/{vmId}")
    public ResponseEntity<CommonResult<?>> getList(@PathVariable("vmId") String vmId, @PageableDefault() Pageable pageable) {
        return ResponseEntity.ok(CommonResult.success(portForwardingService.getList(pageable, vmId)));
    }

    @DeleteMapping("/v1/{id}")
    public ResponseEntity<CommonResult<?>> delete(@PathVariable("id") String id) {
        portForwardingService.delete(id);
        return ResponseEntity.ok(CommonResult.success(null));
    }
}