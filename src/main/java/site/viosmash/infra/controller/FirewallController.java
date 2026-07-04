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
    public CommonResult<?> delete(@PathVariable("id") String firewallId) {
        firewallService.deleteById(firewallId);
        return CommonResult.success(firewallId);
    }


    @PostMapping("/v1/attach")
    public CommonResult<?> attach(@RequestParam("firewallId") String firewallId,
                                  @RequestParam("vmId") String vmId) {
        firewallApplyRuleService.apply(vmId, firewallId);
        return CommonResult.success(true);
    }

    @PostMapping("/v1/detach")
    public CommonResult<?> detach(@RequestParam("firewallId") String firewallId,
                                  @RequestParam("vmId") String vmId) {
        firewallApplyRuleService.remove(vmId, firewallId);
        return CommonResult.success(true);
    }

    @GetMapping("/v1/attach/refresh")
    public CommonResult<CommonResult<?>> refresh(@RequestParam("vmId") String vmId,
                                                 @RequestParam("firewallId") String firewallId) {
        firewallApplyRuleService.refresh(vmId, firewallId);
        return CommonResult.success(CommonResult.success(null));
    }

    @PostMapping("/v1/nat")
    public CommonResult<?> applyNat(@RequestParam("vmId") String vmId) {
        firewallApplyRuleService.applyNat(vmId);
        return CommonResult.success(true);
    }

    @GetMapping("/v1/apply")
    public CommonResult<?> getList(@RequestParam String vmId) {
        return CommonResult.success(firewallApplyRuleService.getList(vmId));
    }
}