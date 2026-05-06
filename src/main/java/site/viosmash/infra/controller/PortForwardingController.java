package site.viosmash.infra.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.*;
import site.viosmash.controller.port.vo.PortForwardingReqVO;
import site.viosmash.service.portForwarding.PortForwardingService;
import viosmash.common.constants.api.ApiPath;
import viosmash.common.pojo.CommonResult;

@RestController
@RequiredArgsConstructor
@RequestMapping(ApiPath.NETWORK_SERVICE_PATH + "/port-forwarding")
@Tag(name = "Port forwarding")
public class PortForwardingController {

    private final PortForwardingService portForwardingService;

    @PostMapping("/v1")
    @Operation(summary = "create port forwarding")
    public CommonResult<?> create(@RequestBody PortForwardingReqVO req) {
        portForwardingService.create(req);
        return CommonResult.success(true);
    }

    @GetMapping("/v1/vm/{vmId}")
    @Operation(summary = "get list forwarding of vm")
    public CommonResult<?> getList(@PathVariable("vmId") String vmId, @PageableDefault()Pageable pageable) {
        return CommonResult.success(portForwardingService.getList(pageable, vmId));
    }

    @DeleteMapping("/v1/{id}")
    public CommonResult<?> delete(@PathVariable("id") String id) {
        portForwardingService.delete(id);
        return CommonResult.success(null);
    }
}