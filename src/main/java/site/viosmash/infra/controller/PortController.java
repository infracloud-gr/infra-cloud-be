package site.viosmash.infra.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import site.viosmash.controller.port.vo.PortCreateReqVO;
import site.viosmash.network.enums.DeviceEnum;
import site.viosmash.service.port.PortService;
import viosmash.common.constants.api.ApiPath;
import viosmash.common.pojo.CommonResult;

import java.util.List;

import static viosmash.common.pojo.CommonResult.success;

@RequiredArgsConstructor
@RestController
@RequestMapping(ApiPath.NETWORK_SERVICE_PATH + "/port")
@Tag(name = "Port", description = "endpoint for managing port of virtual machine/router")
public class PortController {

    private final PortService portService;

    @PostMapping("/v1")
    @Operation(summary = "attach new port to virtual machine/router")
    public CommonResult<?> attachPort(@Valid @RequestBody PortCreateReqVO reqVO) {
        if(reqVO.getDeviceType() == DeviceEnum.ROUTER) {
            portService.createRouterPort(reqVO.getSubnetId(), reqVO.getDeviceId());
        } else {
            portService.attachNewVMPort(reqVO.getDeviceId(), reqVO.getSubnetId());
        }
        return success(null);
    }

    @GetMapping("/v1/{deviceType}/{deviceId}")
    @Operation(summary = "get list port of device")
    public CommonResult<List<?>> getListPortByDevice(@PathVariable("deviceType")Integer device,
                                                     @PathVariable("deviceId") String deviceId) {
        return success(portService.getList(deviceId, device));
    }


    @Operation(summary = "detach port")
    @DeleteMapping("/v1/{id}")
    public CommonResult<Boolean> detachPort(@PathVariable("id") String id) {
        portService.delete(id);
        return success(true);
    }

}