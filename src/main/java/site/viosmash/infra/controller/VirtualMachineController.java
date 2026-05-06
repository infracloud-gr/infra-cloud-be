package site.viosmash.infra.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.*;
import site.viosmash.controller.virutalMachine.vo.VirtualMachineCreateReqVO;
import site.viosmash.controller.virutalMachine.vo.VirtualMachineRespVO;
import site.viosmash.service.virtualMachine.VirtualMachineService;
import viosmash.common.constants.api.ApiPath;
import viosmash.common.pojo.CommonResult;

import java.io.IOException;

@RestController
@RequiredArgsConstructor
@RequestMapping(ApiPath.COMPUTE_SERVICE_PATH + "/virtual-machine")
@Tag(name = "Virtual Machine", description = "Endpoint for managing virtual machine")
public class VirtualMachineController {

    private final VirtualMachineService virtualMachineService;

    @PostMapping("/v1")
    @Operation(summary = "Create new virtual machine")
    public CommonResult<Boolean> createVirtualMachine(@RequestBody VirtualMachineCreateReqVO req) {
        virtualMachineService.createVirtualMachine(req);
        return CommonResult.success(true);
    }

    @GetMapping("/v1")
    @Operation(summary = "get list virtual machine")
    public CommonResult<Page<VirtualMachineRespVO>> getPageVirtualMachine(@PageableDefault()Pageable pageable,
                                                                          @RequestParam(required = false) String keyword,
                                                                          @RequestParam(required = false) Integer status) {

        return CommonResult.success(virtualMachineService.getList(pageable, keyword, status));
    }

    @GetMapping("/v1/{id}")
    @Operation(summary = "get virtual machine by id")
    public CommonResult<VirtualMachineRespVO> getById(@PathVariable("id") String vmId) {
        return CommonResult.success(virtualMachineService.getById(vmId));
    }

    @DeleteMapping("/v1/{id}")
    @Operation(summary = "delete virtual machine")
    public CommonResult<Boolean> delete(@PathVariable("id") String vmId) {
        virtualMachineService.delete(vmId);
        return CommonResult.success(true);
    }

    @PutMapping("/v1/{id}/turn-on")
    @Operation(summary = "turn on virtual machine")
    public CommonResult<Boolean> turnOnVM(@PathVariable("id") String vmId) {
        virtualMachineService.turnOn(vmId);
        return CommonResult.success(true);
    }


    @PutMapping("/v1/{id}/turn-off")
    @Operation(summary = "turn off virtual machine")
    public CommonResult<Boolean> turnOffVM(@PathVariable("id") String id) {

        virtualMachineService.turnOff(id);
        return CommonResult.success(true);
    }

    @GetMapping("/v1/{id}/console")
    public CommonResult<String> console(@PathVariable("id") String vmId) {
        return CommonResult.success(virtualMachineService.console(vmId));
    }

    @PutMapping("/v1/{id}/config/flavor/{flavorId}")
    public CommonResult<String> updateConfig(@PathVariable("id") String vmId,
                                             @PathVariable("flavorId") String flavorId) throws IOException {
        virtualMachineService.updateConfig(vmId, flavorId);
        return CommonResult.success(null);
    }
}