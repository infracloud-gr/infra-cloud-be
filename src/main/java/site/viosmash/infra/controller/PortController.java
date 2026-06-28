package site.viosmash.infra.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import site.viosmash.infra.dto.request.PortCreateRequest;
import site.viosmash.infra.dto.response.CommonResult;
import site.viosmash.infra.service.PortService;
import site.viosmash.infra.util.enums.DeviceType;

import java.util.List;

import static site.viosmash.infra.dto.response.CommonResult.success;

@RequiredArgsConstructor
@RestController
@RequestMapping("/api/port")
public class PortController {

    private final PortService portService;

    @PostMapping("/v1")
    public ResponseEntity<CommonResult<?>> attach(@Valid @RequestBody PortCreateRequest reqVO) {
        if(reqVO.getDeviceType() == DeviceType.ROUTER.getValue()) {
            portService.attachNewRouterPort(reqVO.getDeviceId(), reqVO.getSubnetId());
        } else {
            portService.attachNewVMPort(reqVO.getDeviceId(), reqVO.getSubnetId());
        }
        return ResponseEntity.ok(success(null));
    }

    @GetMapping("/v1/{deviceType}/{deviceId}")
    public CommonResult<List<?>> getListPortByDevice(@PathVariable("deviceType")Integer device,
                                                     @PathVariable("deviceId") String deviceId) {
        return success(portService.getList(deviceId, device));
    }

    @PostMapping("/v1/{id}")
    public CommonResult<Boolean> detach(@PathVariable("id") String id) {
        portService.detachPort(id);
        return success(true);
    }
}