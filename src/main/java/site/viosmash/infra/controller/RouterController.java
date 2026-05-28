package site.viosmash.infra.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import site.viosmash.infra.dto.request.RouterCreateRequest;
import site.viosmash.infra.dto.response.CommonResult;
import site.viosmash.infra.service.RouterService;

@RestController
@RequestMapping("/api/router")
@RequiredArgsConstructor
public class RouterController {

    private final RouterService routerService;

    @PostMapping("/v1")
    public ResponseEntity<CommonResult<?>> create(@Valid @RequestBody RouterCreateRequest req) {
        routerService.create(req);
        return ResponseEntity.ok(CommonResult.success(null));
    }

    @GetMapping("/v1")
    public ResponseEntity<CommonResult<?>> getList(@PageableDefault()Pageable pageable,
                                   @RequestParam(required = false) String keyword,
                                   @RequestParam(required = false) Integer type) {
        return ResponseEntity.ok(CommonResult.success(routerService.getList(pageable, keyword, type)));
    }

    @PatchMapping("/v1/{id}")
    public ResponseEntity<CommonResult<?>> update(@PathVariable("id") String id, @RequestParam("name") String name) {
        routerService.update(id, name);
        return ResponseEntity.ok(CommonResult.success(null));
    }

    @GetMapping("/v1/{id}")
    public ResponseEntity<CommonResult<?>> getById(@PathVariable("id") String id) {
        return ResponseEntity.ok(CommonResult.success(routerService.getById(id)));
    }

    @DeleteMapping("/v1/{id}")
    public ResponseEntity<CommonResult<?>>delete(@PathVariable("id") String id) {
        routerService.delete(id);
        return ResponseEntity.ok(CommonResult.success(null));
    }
}