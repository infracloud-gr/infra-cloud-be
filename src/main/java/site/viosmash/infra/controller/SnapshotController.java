package site.viosmash.infra.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import site.viosmash.infra.dto.request.SnapshotCreateRequest;
import site.viosmash.infra.dto.request.SnapshotUpdateRequest;
import site.viosmash.infra.dto.response.CommonResult;
import site.viosmash.infra.service.SnapshotService;

/**
 * @author Nguyen Quang Phu
 * @since 09/09/2025
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/snapshot")
public class SnapshotController {

    private final SnapshotService snapshotService;

    @PostMapping("/v1")
    public ResponseEntity<CommonResult<?>> create(@Valid @RequestBody SnapshotCreateRequest req) {
        return ResponseEntity.ok(CommonResult.success(snapshotService.create(req)));
    }

    @PutMapping("/v1/{id}")
    public ResponseEntity<CommonResult<?>> update(@PathVariable("id") String id, @RequestBody SnapshotUpdateRequest req) {
        return ResponseEntity.ok(CommonResult.success(snapshotService.update(id, req)));
    }

    @DeleteMapping("/v1/{id}")
    public ResponseEntity<CommonResult<?>> delete(@PathVariable("id") String id) {
        snapshotService.delete(id);
        return ResponseEntity.ok(CommonResult.success(null));
    }

    @GetMapping("/v1")
    public ResponseEntity<CommonResult<?>> getList(@PageableDefault()Pageable pageable,
                                               @RequestParam(required = false) String keyword,
                                               @RequestParam(required = false) String vmId) {
        return ResponseEntity.ok(CommonResult.success(snapshotService.getList(pageable, keyword, vmId)));
    }

    @GetMapping("/v1/{id}/revert")
    @PostMapping
    public CommonResult<?> revert(@PathVariable String id) {
        snapshotService.revert(id);
        return CommonResult.success(null);
    }
}