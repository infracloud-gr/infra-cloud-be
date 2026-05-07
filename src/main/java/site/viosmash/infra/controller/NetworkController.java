package site.viosmash.infra.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import site.viosmash.infra.dto.request.NetworkCreateRequest;
import site.viosmash.infra.dto.request.NetworkUpdateRequest;
import site.viosmash.infra.dto.response.CommonResult;
import site.viosmash.infra.service.NetworkService;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/network")
public class NetworkController {

    private final NetworkService networkService;

    @PostMapping("/v1")
    public ResponseEntity<CommonResult<?>> create(@Valid @RequestBody NetworkCreateRequest req) {
        networkService.create(req);
        return ResponseEntity.ok(CommonResult.success(null));
    }

    @PutMapping("/v1/{id}")
    public ResponseEntity<CommonResult<?>> update(@PathVariable("id") String id,
                                                  @Valid @RequestBody NetworkUpdateRequest req) {
        networkService.update(id, req);
        return ResponseEntity.ok(CommonResult.success(null));
    }

    @GetMapping("/v1/{id}")
    public ResponseEntity<CommonResult<?>> getById(@PathVariable("id") String id) {
        return ResponseEntity.ok(CommonResult.success(networkService.getById(id)));
    }

    @GetMapping("/v1")
    public ResponseEntity<CommonResult<?>> getList(@PageableDefault() Pageable pageable,
                                                   @RequestParam(required = false) String keyword) {
        return ResponseEntity.ok(CommonResult.success(networkService.getList(keyword, pageable)));
    }


    @DeleteMapping("/v1/{id}")
    public ResponseEntity<CommonResult<?>> delete(@PathVariable("id") String networkId) {
        networkService.delete(networkId);
        return ResponseEntity.ok(CommonResult.success(networkId));
    }

}