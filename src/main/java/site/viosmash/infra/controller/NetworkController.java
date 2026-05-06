package site.viosmash.infra.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.*;
import site.viosmash.controller.network.vo.NetworkCreateReqVO;
import site.viosmash.controller.network.vo.NetworkRespVO;
import site.viosmash.controller.network.vo.NetworkUpdateReqVO;
import site.viosmash.dal.dataobject.Network;
import site.viosmash.service.network.NetworkService;
import viosmash.common.constants.api.ApiPath;
import viosmash.common.pojo.CommonResult;

@RestController
@RequiredArgsConstructor
@RequestMapping(ApiPath.NETWORK_SERVICE_PATH + "/network")
@Tag(name = "Network", description = "Endpoint for managing networks")
public class NetworkController {

    private final NetworkService networkService;

    @PostMapping("/v1")
    @Operation(summary = "Create new network")
    public CommonResult<?> create(@Valid @RequestBody NetworkCreateReqVO req) {
        networkService.create(req);
        return CommonResult.success(null);
    }

    @PutMapping("/v1/{id}")
    @Operation(summary = "update network")
    public CommonResult<?> update(@PathVariable("id") String id,
                                         @Valid @RequestBody NetworkUpdateReqVO req) {
        networkService.update(id, req);
        return CommonResult.success(null);
    }

    @GetMapping("/v1/{id}")
    @Operation(summary = "get by id")
    public CommonResult<?> getById(@PathVariable("id") String id) {
        return CommonResult.success(networkService.getById(id));
    }

    @GetMapping("/v1")
    @Operation(summary = "get page network by project")
    public CommonResult<Page<NetworkRespVO>> getList(@PageableDefault()Pageable pageable,
                                                     @RequestParam(required = false) String keyword) {
        return CommonResult.success(networkService.getList(keyword, pageable));
    }


    @DeleteMapping("/v1/{networkId}")
    @Operation(summary = "delete network by id")
    public CommonResult<String> deleteNetwork(@PathVariable("networkId") String networkId) {
        networkService.delete(networkId);
        return CommonResult.success(networkId);
    }

}