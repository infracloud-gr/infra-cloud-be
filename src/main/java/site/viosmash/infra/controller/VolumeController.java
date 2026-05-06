package site.viosmash.infra.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.*;
import site.viosmash.controller.volume.vo.VolumeCreatedReqVO;
import site.viosmash.controller.volume.vo.VolumeResizeReqVO;
import site.viosmash.service.VolumeService;
import viosmash.common.constants.api.ApiPath;
import viosmash.common.pojo.CommonResult;

@RequiredArgsConstructor
@RestController
@RequestMapping(ApiPath.STORAGE_SERVICE_PATH + "/volume")
@Tag(name = "Volume", description = "Endpoint for managing volume of virtual machine")
public class VolumeController {

    private final VolumeService volumeService;

    @PatchMapping("/v1/resize")
    public CommonResult<?> resize(@RequestBody VolumeResizeReqVO req) {
        volumeService.resize(req.getVolumeId(), req.getSizeGB());
        return CommonResult.success(true);
    }

    @DeleteMapping("/v1/{id}")
    public CommonResult<?> delete(@PathVariable("id") String id) {
        volumeService.delete(id, false);
        return CommonResult.success(true);
    }

    @PostMapping("/v1")
    public CommonResult<?> create(@RequestBody VolumeCreatedReqVO req) {
        volumeService.create(req).getId();
        return CommonResult.success(null);
    }

    @GetMapping("/v1")
    @Operation(summary = "get list volume")
    public CommonResult<Page<?>> getPage(@PageableDefault()Pageable pageable,
                                                    @RequestParam(required = false) Integer status,
                                                    @RequestParam(required = false) String vmId) {
        return CommonResult.success(volumeService.getList(pageable, status, vmId));
    }

    @PatchMapping("/v1/{id}/attach/vm/{vmId}")
    public CommonResult<?> attach(@PathVariable("id") String id, @PathVariable("vmId") String vmId) {
        volumeService.attach(id, vmId);
        return CommonResult.success(true);
    }

    @PatchMapping("/v1/{id}/detach/vm/{vmId}")
    public CommonResult<?> detach(@PathVariable("id") String id, @PathVariable("vmId") String vmId) {
        volumeService.detach(id, vmId);
        return CommonResult.success(true);
    }
}