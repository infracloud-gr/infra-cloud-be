package site.viosmash.infra.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import site.viosmash.infra.dto.request.FlavorCreateRequest;
import site.viosmash.infra.dto.request.FlavorUpdateRequest;
import site.viosmash.infra.dto.response.CommonResult;
import site.viosmash.infra.service.FlavorService;

@RestController
@RequestMapping("/api/flavor")
@RequiredArgsConstructor
public class FlavorController {

    private final FlavorService flavorService;

    @PostMapping("/v1")
    public ResponseEntity<CommonResult<?>> createFlavor(@Valid @RequestBody FlavorCreateRequest req) {
        flavorService.create(req);
        return ResponseEntity.ok(CommonResult.success(null));
    }

    @GetMapping("/v1")
    public ResponseEntity<CommonResult<?>> getList(@PageableDefault() Pageable pageable,
                                                   @RequestParam(required = false) String keyword,
                                                   @RequestParam(required = false) Integer billingType) {
        return ResponseEntity.ok(CommonResult.success(flavorService.getList(pageable, keyword, billingType)));
    }

    @PutMapping("/v1/{id}")
    public ResponseEntity<CommonResult<?>> updateFlavor(@PathVariable("id") String id,
                                                        @Valid @RequestBody FlavorUpdateRequest req) {
        flavorService.update(id, req);
        return ResponseEntity.ok(CommonResult.success(null));
    }

    @DeleteMapping("/v1/{id}")
    public ResponseEntity<CommonResult<?>> delete(@PathVariable("id") String id) {
        flavorService.delete(id);
        return ResponseEntity.ok(CommonResult.success(null));
    }

    @GetMapping("/v1/{id}")
    public ResponseEntity<CommonResult<?>> getById(@PathVariable("id") String id) {
        return ResponseEntity.ok(CommonResult.success(flavorService.getById(id)));
    }

    @GetMapping("/v1/aggregate")
    public ResponseEntity<CommonResult<?>> getAggregate() {
        return ResponseEntity.ok(CommonResult.success(flavorService.aggregate()));
    }
}