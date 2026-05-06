package site.viosmash.infra.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.*;
import site.viosmash.controller.router.vo.RouterCreateReqVO;
import site.viosmash.dal.dataobject.Router;
import site.viosmash.service.router.RouterService;
import viosmash.common.constants.api.ApiPath;
import viosmash.common.pojo.CommonResult;

/**
 * @author Nguyen Quang Phu
 * @since 30/09/2025
 */
@RestController
@RequestMapping(ApiPath.NETWORK_SERVICE_PATH + "/router")
@RequiredArgsConstructor
@Tag(name = "Router", description = "endpoint for managing router")
public class RouterController {

    private final RouterService routerService;

    @PostMapping("/v1")
    @Operation(summary = "create router")
    public CommonResult<String> createRouter(@RequestBody RouterCreateReqVO req) {
        Router router = routerService.createRouter(req.getName(), req.getType(), null );
        return CommonResult.success(router.getId());
    }

    @GetMapping("/v1")
    @Operation(summary = "get list router")
    public CommonResult<?> getList(@PageableDefault()Pageable pageable,
                                   @RequestParam(required = false) String keyword,
                                   @RequestParam(required = false) Integer type) {
        return CommonResult.success(routerService.getList(pageable, keyword, type));
    }

    @PatchMapping("/v1/{id}")
    @Operation(summary = "update router name")
    public CommonResult<String> updateRouterName(@PathVariable("id") String id, @RequestParam("name") String name) {
        routerService.updateRouter(id, name);
        return CommonResult.success(null);
    }

    @GetMapping("/v1/{id}")
    public CommonResult<?> getDetail(@PathVariable("id") String id) {
        return CommonResult.success(routerService.getById(id));
    }

    @DeleteMapping("/v1/{id}")
    @Operation(summary = "delete router")
    public CommonResult<Boolean> delete(@PathVariable("id") String id) {
        routerService.delete(id);
        return CommonResult.success(true);
    }
}