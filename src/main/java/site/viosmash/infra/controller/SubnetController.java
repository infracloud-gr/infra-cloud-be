package site.viosmash.infra.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.*;
import site.viosmash.controller.subnet.vo.SubnetCreateReqVO;
import site.viosmash.controller.subnet.vo.SubnetRespVO;
import site.viosmash.controller.subnet.vo.SubnetUpdateReqVO;
import site.viosmash.service.subnet.SubnetService;
import viosmash.common.constants.api.ApiPath;
import viosmash.common.pojo.CommonResult;

@RestController
@RequiredArgsConstructor
@Tag(name = "Subnet", description = "Endpoint for managing subnet")
@RequestMapping(ApiPath.NETWORK_SERVICE_PATH + "/subnet")
public class SubnetController {

    private final SubnetService subnetService;

    @PostMapping("/v1")
    @Operation(summary = "Create new subnet")
    public CommonResult<?> createSubnet(@RequestBody SubnetCreateReqVO req) {
        subnetService.create(req);
        return CommonResult.success(null);
    }

    @GetMapping("/v1/network/{networkId}")
    @Operation(summary = "Get page subnet")
    public CommonResult<Page<SubnetRespVO>> getPageSubnet(@PathVariable("networkId") String networkId,
                                                          @PageableDefault()Pageable pageable,
                                                          @RequestParam(required = false) String keyword) {
        return CommonResult.success(subnetService.getList(pageable, networkId, keyword));
    }

    @DeleteMapping("/v1/{subnetId}")
    @Operation(summary = "delete subnet")
    public CommonResult<Boolean> deleteSubnet(@PathVariable("subnetId") String subnetId) {
        subnetService.delete(subnetId);
        return CommonResult.success(true);
    }

    @GetMapping("/v1/{id}")
    @Operation(summary = "get subnet")
    public CommonResult<SubnetRespVO> getById(@PathVariable("id") String id) {
        return CommonResult.success(subnetService.getById(id));
    }

    @PutMapping("/v1/{id}")
    @Operation(summary = "update")
    public CommonResult<Boolean> update(@PathVariable("id") String id,
                                        @RequestBody SubnetUpdateReqVO req) {
        subnetService.update(id, req);
        return CommonResult.success(true);
    }
}