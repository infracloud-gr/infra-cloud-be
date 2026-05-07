package site.viosmash.infra.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import site.viosmash.infra.dto.request.FirewallRuleCreateRequest;
import site.viosmash.infra.dto.request.FirewallRuleUpdateRequest;
import site.viosmash.infra.dto.response.CommonResult;
import site.viosmash.infra.service.FirewallRuleService;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/firewall-rule")
public class FirewallRuleController {

    private final FirewallRuleService firewallRuleService;

    @PostMapping("/v1")
    public ResponseEntity<CommonResult<?>> create(@Valid @RequestBody FirewallRuleCreateRequest req) {
        firewallRuleService.create(req);
        return ResponseEntity.ok(CommonResult.success(null));
    }

    @GetMapping("/v1/firewall/{firewallId}")
    public ResponseEntity<CommonResult<?>> getList(@PageableDefault() Pageable pageable,
                                                   @PathVariable("firewallId") String firewallId,
                                                   @RequestParam(required = false) Integer protocol) {
        return ResponseEntity.ok( CommonResult.success(firewallRuleService.getList(pageable, firewallId, protocol)));
    }

    @PutMapping("/v1/{id}")
    public ResponseEntity<CommonResult<?>> update(@PathVariable("id") String id, @RequestBody FirewallRuleUpdateRequest req) {
        firewallRuleService.update(id, req);
        return ResponseEntity.ok(CommonResult.success(null));
    }

    @GetMapping("/v1/{id}")
    public CommonResult<?> getById(@PathVariable("id") String id) {
        return CommonResult.success(firewallRuleService.getById(id));
    }

    @DeleteMapping("/v1/{id}")
    public CommonResult<?> delete(@PathVariable("id") String id) {
        firewallRuleService.deleteById(id);
        return CommonResult.success(null);
    }

}