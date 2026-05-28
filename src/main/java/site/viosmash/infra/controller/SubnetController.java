package site.viosmash.infra.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import site.viosmash.infra.dto.request.SubnetCreateRequest;
import site.viosmash.infra.dto.request.SubnetUpdateRequest;
import site.viosmash.infra.dto.response.CommonResult;
import site.viosmash.infra.service.SubnetService;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/subnet")
public class SubnetController {

    private final SubnetService subnetService;

    @PostMapping("/v1")
    public ResponseEntity<CommonResult<?>> create(@Valid @RequestBody SubnetCreateRequest req) {
        subnetService.create(req);
        return ResponseEntity.ok(CommonResult.success(null));
    }

    @GetMapping("/v1")
    public ResponseEntity<CommonResult<?>> getList(
            @PageableDefault() Pageable pageable,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String networkId) {
        return ResponseEntity.ok(CommonResult.success(subnetService.getList(pageable, networkId, keyword)));
    }

    @DeleteMapping("/v1/{id}")
    public ResponseEntity<CommonResult<?>> delete(@PathVariable("id") String subnetId) {
        subnetService.delete(subnetId);
        return ResponseEntity.ok(CommonResult.success(true));
    }

    @GetMapping("/v1/{id}")
    public ResponseEntity<CommonResult<?>> getById(@PathVariable("id") String id) {
        return ResponseEntity.ok(CommonResult.success(subnetService.getById(id)));
    }

    @PutMapping("/v1/{id}")
    public ResponseEntity<CommonResult<?>> update(@PathVariable("id") String id,
                                                  @RequestBody SubnetUpdateRequest req) {
        subnetService.update(id, req);
        return ResponseEntity.ok(CommonResult.success(true));
    }
}