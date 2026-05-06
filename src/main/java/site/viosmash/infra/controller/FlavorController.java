package site.viosmash.infra.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.*;
import site.viosmash.controller.flavor.vo.FlavorCreateReqVO;
import site.viosmash.controller.flavor.vo.FlavorRespVO;
import site.viosmash.controller.flavor.vo.FlavorUpdateReqVO;
import site.viosmash.service.flavor.FlavorService;
import viosmash.common.constants.api.ApiPath;
import viosmash.common.pojo.CommonResult;

/**
 * @author Nguyen Quang Phu
 */

@RestController
@RequestMapping(ApiPath.COMPUTE_SERVICE_PATH + "/flavor")
@RequiredArgsConstructor
@Tag(name = "Flavor", description = "Endpoint for managing virtual machine package")
public class FlavorController {
    private final FlavorService flavorService;

    @PostMapping("/v1")
    @Operation(summary = "Create package")
    public CommonResult<Boolean> createFlavor(@RequestBody FlavorCreateReqVO req) {
        flavorService.createNewFlavor(req);
        return CommonResult.success(true);
    }

    @GetMapping("/v1")
    @Operation(summary = "get page flavor")
    public CommonResult<Page<FlavorRespVO>> getList(@PageableDefault()Pageable pageable,
                                                          @RequestParam(required = false) String keyword) {
        return CommonResult.success(flavorService.getList(pageable, keyword));
    }

    @PutMapping("/v1/{id}")
    @Operation(summary = "update")
    public CommonResult<Boolean> updateFlavor(@PathVariable("id") String id,
                                                   @RequestBody FlavorUpdateReqVO req) {
        flavorService.updateFlavor(id, req);
        return CommonResult.success(true);
    }

    @DeleteMapping("/v1/{id}")
    @Operation(summary = "delete")
    public CommonResult<Boolean> delete(@PathVariable("id") String id) {
        flavorService.delete(id);
        return CommonResult.success(true);
    }

    @GetMapping("/v1/{id}")
    @Operation(summary = "get by id")
    public CommonResult<FlavorRespVO> getById(@PathVariable("id") String id) {
        return CommonResult.success(flavorService.getById(id));
    }
}