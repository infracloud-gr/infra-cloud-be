package site.viosmash.infra.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.*;
import site.viosmash.controller.firewall.vo.firewall.FirewallCreateReqVO;
import site.viosmash.controller.firewall.vo.firewall.FirewallRespVO;
import site.viosmash.controller.firewall.vo.firewall.FirewallUpdateReqVO;
import site.viosmash.controller.port.vo.PortForwardingReqVO;
import site.viosmash.network.enums.DeviceEnum;
import site.viosmash.service.firewall.FirewallApplyRuleService;
import site.viosmash.service.firewall.FirewallService;
import site.viosmash.service.portForwarding.PortForwardingService;
import viosmash.common.constants.api.ApiPath;
import viosmash.common.pojo.CommonResult;

@RestController
@RequiredArgsConstructor
@Tag(name = "Firewall")
@RequestMapping(ApiPath.NETWORK_SERVICE_PATH + "/firewall")
public class FirewallController {

    private final FirewallService firewallService;

    private final FirewallApplyRuleService firewallApplyRuleService;

    @PostMapping("/v1")
    @Operation(summary = "create new firewall")
    public CommonResult<Boolean> create(@Valid @RequestBody FirewallCreateReqVO req) {
        firewallService.create(req);
        return CommonResult.success(true);
    }

    @GetMapping("/v1")
    @Operation(summary = "get list firewall")
    public CommonResult<Page<FirewallRespVO>> getList(@PageableDefault() Pageable pageable,
                                                      @RequestParam(required = false) String keyword,
                                                      @RequestParam(required = false) Integer isApply) {
        return CommonResult.success(firewallService.getList(pageable, keyword, isApply));
    }

    @PutMapping("/v1/{id}")
    @Operation(summary = "update firewall by id")
    public CommonResult<?> updateFirewall(@PathVariable("id") String firewallId,
                                          @RequestBody FirewallUpdateReqVO req) {
        firewallService.update(firewallId, req);
        return CommonResult.success(null);
    }


    @GetMapping("/v1/{id}")
    @Operation(summary = "get by id")
    public CommonResult<?> updateFirewall(@PathVariable("id") String firewallId) {
        return CommonResult.success(firewallService.getById(firewallId));
    }


    @DeleteMapping("/v1/{id}")
    @Operation(summary = "delete firewall by id")
    public CommonResult<String> deleteById(@PathVariable("id") String firewallId) {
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
                                        @RequestParam("deviceType") DeviceEnum deviceEnum) {
        firewallApplyRuleService.removeApplyRules(
                firewallId,
                deviceId,
                deviceEnum
        );
        return CommonResult.success(true);
    }

    @GetMapping("/v1/device/{device}/id/{deviceId}")
    @Operation(summary = "get list firewall have applied to device")
    public CommonResult<?> getListByDevice(@PathVariable("device") Integer device,
                                           @PathVariable("deviceId") String deviceId) {
        return CommonResult.success(firewallApplyRuleService.getListByDevice(device, deviceId));
    }
}