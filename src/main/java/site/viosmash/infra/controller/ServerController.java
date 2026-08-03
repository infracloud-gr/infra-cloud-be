package site.viosmash.infra.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import site.viosmash.infra.dto.request.ServerCreateRequest;
import site.viosmash.infra.dto.request.ServerUpdateRequest;
import site.viosmash.infra.dto.response.CommonResult;
import site.viosmash.infra.service.ServerService;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/server")
public class ServerController {

    private final ServerService serverService;

    @PostMapping("/v1")
    public ResponseEntity<CommonResult<?>> create(@Valid @RequestBody ServerCreateRequest req) {
        serverService.create(req);
        return ResponseEntity.ok(CommonResult.success(true));
    }

    @GetMapping("/v1")
    public ResponseEntity<CommonResult<?>> getList(@PageableDefault() Pageable pageable,
                                                   @RequestParam(required = false) Integer type,
                                                   @RequestParam(required = false) String keyword,
                                                   @RequestParam(required = false) Integer status) {
        return ResponseEntity.ok(CommonResult.success(serverService.getList(
                pageable, type, keyword, status
        )));
    }

    @PutMapping("/v1/{id}")
    public ResponseEntity<CommonResult<?>> update(@PathVariable("id") String id, @Valid @RequestBody ServerUpdateRequest req) {
        serverService.update(id, req);
        return ResponseEntity.ok(CommonResult.success(null));
    }


    @GetMapping("/v1/{id}")
    public ResponseEntity<CommonResult<?>> getById(@PathVariable("id") String id) {
        return ResponseEntity.ok(CommonResult.success(serverService.getById(id)));
    }

    @DeleteMapping("/v1/{id}")
    public ResponseEntity<CommonResult<?>> delete(@PathVariable("id") String id) {
        serverService.delete(id);
        return ResponseEntity.ok(CommonResult.success(null));
    }

    @PostMapping("/v1/refresh")
    public ResponseEntity<CommonResult<?>> refresh() {
        this.serverService.refresh();
        return ResponseEntity.ok(CommonResult.success(null));
    }
}