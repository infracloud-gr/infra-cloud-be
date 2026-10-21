package site.viosmash.infra.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import site.viosmash.infra.dto.request.VirtualMachineCreateRequest;
import site.viosmash.infra.dto.request.VirtualMachineRebuildRequest;
import site.viosmash.infra.dto.request.VirtualMachineUpdateConfigRequest;
import site.viosmash.infra.dto.request.VirtualMachineChangePasswordRequest;
import site.viosmash.infra.dto.response.CommonResult;
import site.viosmash.infra.service.VirtualMachineService;

import java.io.IOException;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/virtual-machine")
public class VirtualMachineController {

    private final VirtualMachineService virtualMachineService;

    @PostMapping("/v1")
    public ResponseEntity<CommonResult<?>> create(@Valid @RequestBody VirtualMachineCreateRequest req) {
        virtualMachineService.create(req);
        return ResponseEntity.ok(CommonResult.success(null));
    }

    @PostMapping("/v1/{id}/re")
    public ResponseEntity<CommonResult<?>> recreate(@PathVariable("id") String id) {
        virtualMachineService.recreate(id);
        return ResponseEntity.ok(CommonResult.success(null));
    }

    @GetMapping("/v1")
    public ResponseEntity<CommonResult<?>> getList(@PageableDefault() Pageable pageable,
                                                   @RequestParam(required = false) String keyword,
                                                   @RequestParam(required = false) Integer status) {

        return ResponseEntity.ok(CommonResult.success(virtualMachineService.getList(pageable, keyword, status)));
    }

    @GetMapping("/v1/{id}")
    public ResponseEntity<CommonResult<?>> getById(@PathVariable("id") String vmId) {
        return ResponseEntity.ok(CommonResult.success(virtualMachineService.getById(vmId)));
    }

    @DeleteMapping("/v1/{id}")
    public ResponseEntity<CommonResult<?>> delete(@PathVariable("id") String vmId) {
        virtualMachineService.delete(vmId);
        return ResponseEntity.ok(CommonResult.success(null));
    }

    @PutMapping("/v1/{id}/turn-on")
    public ResponseEntity<CommonResult<?>> turnOn(@PathVariable("id") String vmId) {
        virtualMachineService.turnOn(vmId);
        return ResponseEntity.ok(CommonResult.success(null));
    }


    @PutMapping("/v1/{id}/turn-off")
    public ResponseEntity<CommonResult<?>> turnOff(@PathVariable("id") String id) {
        virtualMachineService.turnOff(id);
        return ResponseEntity.ok(CommonResult.success(null));
    }

    @PostMapping("/v1/config")
    public ResponseEntity<CommonResult<?>> updateConfig(@RequestBody VirtualMachineUpdateConfigRequest request) throws IOException {
        virtualMachineService.updateConfig(request);
        return ResponseEntity.ok(CommonResult.success(null));
    }

    @PostMapping("/v1/os")
    public ResponseEntity<CommonResult<?>> rebuild(@RequestBody VirtualMachineRebuildRequest request) {
        virtualMachineService.rebuild(request);
        return ResponseEntity.ok(CommonResult.success(null));
    }

    @PostMapping("/v1/change-password")
    public ResponseEntity<CommonResult<?>> changePassword(@Valid @RequestBody VirtualMachineChangePasswordRequest request) {
        virtualMachineService.changePassword(request);
        return ResponseEntity.ok(CommonResult.success(null));
    }
}