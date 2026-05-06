package site.viosmash.infra.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.*;
import site.viosmash.controller.firewall.vo.rule.FirewallRuleCreateReqVO;
import site.viosmash.controller.firewall.vo.rule.FirewallRuleRespVO;
import site.viosmash.controller.firewall.vo.rule.FirewallRulesUpdateReqVO;
import site.viosmash.service.firewall.FirewallRuleService;
import viosmash.common.constants.api.ApiPath;
import viosmash.common.pojo.CommonResult;

@RestController
@RequiredArgsConstructor
@Tag(name = "Firewall Rules")
@RequestMapping(ApiPath.NETWORK_SERVICE_PATH + "/firewall-rule")
public class FirewallRuleController {

    private final FirewallRuleService firewallRuleService;

    @PostMapping("/v1")
    @Operation(summary = "create new rules for firewall")
    public CommonResult<?> create(@RequestBody FirewallRuleCreateReqVO req) {
        firewallRuleService.create(req);
        return CommonResult.success(null);
    }

    @GetMapping("/v1/firewall/{firewallId}")
    @Operation(summary = "get page rules of firewall")
    public CommonResult<Page<FirewallRuleRespVO>> getList(@PageableDefault()Pageable pageable,
                                                          @PathVariable("firewallId") String firewallId,
                                                          @RequestParam(required = false) Integer protocol) {
        return CommonResult.success(firewallRuleService.getList(pageable, firewallId, protocol));
    }

    @PutMapping("/v1/{id}")
    @Operation(summary = "update firewall")
    public CommonResult<?> update(@PathVariable("id") String firewallRulesId, @RequestBody FirewallRulesUpdateReqVO req) {
        firewallRuleService.update(firewallRulesId, req);
        return CommonResult.success(null);
    }

    @GetMapping("/v1/{id}")
    @Operation(summary = "get by id")
    public CommonResult<?> getById(@PathVariable("id") String id) {
        return CommonResult.success(firewallRuleService.getById(id));
    }

    @DeleteMapping("/v1/{id}")
    @Operation(summary = "delete firewall")
    public CommonResult<?> delete(@PathVariable("id") String firewallRulesId) {
        firewallRuleService.deleteById(firewallRulesId);
        return CommonResult.success(null);
    }

}