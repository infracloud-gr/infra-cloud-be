package site.viosmash.infra.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import site.viosmash.infra.dto.request.VolumeCreatedRequest;
import site.viosmash.infra.dto.request.VolumeResizeRequest;
import site.viosmash.infra.dto.response.CommonResult;
import site.viosmash.infra.service.VolumeService;

@RequiredArgsConstructor
@RestController
@RequestMapping("/api/volume")
public class VolumeController {

    private final VolumeService volumeService;

    @PatchMapping("/v1/resize")
    public ResponseEntity<CommonResult<?>> resize(@RequestBody VolumeResizeRequest req) {
        volumeService.resize(req.getVolumeId(), req.getSizeGB());
        return ResponseEntity.ok(CommonResult.success(null));
    }

    @DeleteMapping("/v1/{id}")
    public ResponseEntity<CommonResult<?>> delete(@PathVariable("id") String id) {
        volumeService.delete(id, false);
        return ResponseEntity.ok(CommonResult.success(null));
    }

    @PostMapping("/v1")
    public ResponseEntity<CommonResult<?>> create(@RequestBody VolumeCreatedRequest req) {
        volumeService.create(req);
        return ResponseEntity.ok(CommonResult.success(null));
    }

    @GetMapping("/v1")
    public ResponseEntity<CommonResult<?>> getList(@PageableDefault() Pageable pageable,
                                                   @RequestParam(required = false) Integer status,
                                                   @RequestParam(required = false) String vmId) {
        return ResponseEntity.ok(CommonResult.success(volumeService.getList(pageable, status, vmId)));
    }

    @PatchMapping("/v1/{id}/attach/vm/{vmId}")
    public ResponseEntity<CommonResult<?>> attach(@PathVariable("id") String id,
                                                  @PathVariable("vmId") String vmId) {
        volumeService.attach(id, vmId);
        return ResponseEntity.ok(CommonResult.success(null));
    }

    @PatchMapping("/v1/{id}/detach/vm/{vmId}")
    public ResponseEntity<CommonResult<?>> detach(@PathVariable("id") String id,
                                                  @PathVariable("vmId") String vmId) {
        volumeService.detach(id, vmId);
        return ResponseEntity.ok(CommonResult.success(null));
    }
}