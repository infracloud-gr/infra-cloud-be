package site.viosmash.infra.controller;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import site.viosmash.infra.dto.response.CommonResult;
import site.viosmash.infra.entity.BaseEntity;
import site.viosmash.infra.entity.SystemFeature;
import site.viosmash.infra.service.SystemFeatureService;

import java.util.List;

@RestController
@RequestMapping("/api/system-features")
@RequiredArgsConstructor
@FieldDefaults(makeFinal = true, level = AccessLevel.PRIVATE)
public class SystemFeatureController {

    SystemFeatureService systemFeatureService;

    @GetMapping
    public ResponseEntity<CommonResult<?>> getList(@PageableDefault()Pageable pageable,
                                                   @RequestParam(required = false) String keyword) {
        return ResponseEntity.ok(CommonResult.success(systemFeatureService.getList(pageable, keyword)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<CommonResult<?>> getFeatureById(@PathVariable String id) {
        SystemFeature feature = systemFeatureService.getFeatureById(id);
        if (feature != null) {
            return ResponseEntity.ok(CommonResult.success(feature));
        }
        return ResponseEntity.ok(CommonResult.error("Not found", 404));
    }

    @PostMapping
    public ResponseEntity<CommonResult<?>> createFeature(@RequestBody SystemFeature feature) {
        return ResponseEntity.ok(CommonResult.success(systemFeatureService.createFeature(feature)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<CommonResult<?>> updateFeature(@PathVariable String id, @RequestBody SystemFeature feature) {
        feature.setId(id);
        return ResponseEntity.ok(CommonResult.success(systemFeatureService.updateFeature(feature)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<CommonResult<?>> deleteFeature(@PathVariable String id) {
        systemFeatureService.deleteFeature(id);
        return ResponseEntity.ok(CommonResult.success(null));
    }
}
