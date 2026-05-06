package site.viosmash.infra.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.*;
import site.viosmash.controller.snapshot.vo.SnapshotCreateReqVO;
import site.viosmash.controller.snapshot.vo.SnapshotUpdateReqVO;
import site.viosmash.service.SnapshotService;
import viosmash.common.constants.api.ApiPath;
import viosmash.common.pojo.CommonResult;

/**
 * @author Nguyen Quang Phu
 * @since 09/09/2025
 */
@RestController
@Tag(name = "Snapshot", description = "endpoint for managing snapshot")
@RequiredArgsConstructor
@RequestMapping(ApiPath.STORAGE_SERVICE_PATH + "/snapshot")
public class SnapshotController {

    private final SnapshotService snapshotService;

    @PostMapping("/v1")
    @Operation(summary = "create snapshot")
    public CommonResult<?> create(@Valid @RequestBody SnapshotCreateReqVO req) {
        return CommonResult.success(snapshotService.create(req));
    }

    @PutMapping("/v1/{id}")
    @Operation(summary = "update snapshot")
    public CommonResult<?> update(@PathVariable("id") String id, @RequestBody SnapshotUpdateReqVO req) {
        return CommonResult.success(snapshotService.update(id, req));
    }

    @DeleteMapping("/v1/{id}")
    @Operation(summary = "delete snapshot")
    public CommonResult<Boolean> delete(@PathVariable("id") String id) {
        snapshotService.delete(id);
        return CommonResult.success(true);
    }

    @GetMapping("/v1")
    @Operation(summary = "get page snapshot")
    public CommonResult<?> getList(@PageableDefault()Pageable pageable,
                                               @RequestParam(required = false) String keyword,
                                               @RequestParam(required = false) String vmId) {
        return CommonResult.success(snapshotService.getList(pageable, keyword, vmId));
    }

    @GetMapping("/v1/{id}/revert")
    @PostMapping
    public CommonResult<?> revert(@PathVariable String id) {
        snapshotService.revert(id);
        return CommonResult.success(null);
    }
}