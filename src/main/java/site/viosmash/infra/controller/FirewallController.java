package site.viosmash.infra.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import site.viosmash.infra.dto.request.FirewallCreateRequest;
import site.viosmash.infra.dto.request.FirewallUpdateRequest;
import site.viosmash.infra.dto.response.CommonResult;
import site.viosmash.infra.service.FirewallApplyRuleService;
import site.viosmash.infra.service.FirewallService;
import site.viosmash.infra.util.enums.DeviceType;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/firewall")
public class FirewallController {

    private final FirewallService firewallService;

    private final FirewallApplyRuleService firewallApplyRuleService;

    @PostMapping("/v1")
    public ResponseEntity<CommonResult<?>> create(@Valid @RequestBody FirewallCreateRequest req) {
        firewallService.create(req);
        return ResponseEntity.ok(CommonResult.success(null));
    }

    @GetMapping("/v1")
    public ResponseEntity<CommonResult<?>> getList(@PageableDefault() Pageable pageable,
                                                   @RequestParam(required = false) String keyword,
                                                   @RequestParam(required = false) Integer isApply) {
        return ResponseEntity.ok(CommonResult.success(firewallService.getList(pageable, keyword, isApply)));
    }

    @PutMapping("/v1/{id}")
    public ResponseEntity<CommonResult<?>> update(@PathVariable("id") String firewallId,
                                                  @RequestBody FirewallUpdateRequest req) {
        firewallService.update(firewallId, req);
        return ResponseEntity.ok(CommonResult.success(null));
    }


    @GetMapping("/v1/{id}")
    public CommonResult<?> getById(@PathVariable("id") String id) {
        return CommonResult.success(firewallService.getById(id));
    }


    @DeleteMapping("/v1/{id}")
    public CommonResult<String> delete(@PathVariable("id") String firewallId) {
        firewallService.deleteById(firewallId);
        return CommonResult.success(firewallId);
    }


    @PostMapping("/v1/{firewallId}/resources")
    public CommonResult<Boolean> apply(
            @PathVariable("firewallId") String firewallId,
            @RequestParam("deviceId") String deviceId,
            @RequestParam("deviceType") Integer deviceEnum) {
        firewallApplyRuleService.apply(firewallId, deviceId, deviceEnum);
        return CommonResult.success(true);
    }

    @PostMapping("/v1/nat")
    public CommonResult<Boolean> applyNat(@RequestParam("vmId") String vmId) {
        firewallApplyRuleService.applyNat(vmId);
        return CommonResult.success(true);
    }

    @DeleteMapping("/v1/{firewallId}/applies")
    public CommonResult<Boolean> remove(@PathVariable("firewallId") String firewallId,
                                        @RequestParam("deviceId") String deviceId,
                                        @RequestParam("deviceType") DeviceType deviceEnum) {
        firewallApplyRuleService.removeApplyRules(
                firewallId,
                deviceId,
                deviceEnum
        );
        return CommonResult.success(true);
    }

    @GetMapping("/v1/device/{device}/id/{deviceId}")
    public CommonResult<?> getListByDevice(@PathVariable("device") Integer device,
                                           @PathVariable("deviceId") String deviceId) {
        return CommonResult.success(firewallApplyRuleService.getListByDevice(device, deviceId));
    }
}