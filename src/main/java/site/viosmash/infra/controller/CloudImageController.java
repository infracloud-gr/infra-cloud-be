package site.viosmash.infra.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import site.viosmash.infra.dto.request.CloudImageCreateRequest;
import site.viosmash.infra.dto.response.CommonResult;
import site.viosmash.infra.service.CloudImageService;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/cloud-image")
public class CloudImageController {

    private final CloudImageService cloudImageService;

    @PostMapping("/v1")
    public ResponseEntity<CommonResult<?>> create(@Valid @RequestBody CloudImageCreateRequest req) {
        cloudImageService.create(req);
        return ResponseEntity.ok(CommonResult.success(null));
    }

    @GetMapping("/v1")
    public ResponseEntity<CommonResult<?>> getList(@PageableDefault() Pageable pageable,
                                                   @RequestParam(required = false) String keyword,
                                                   @RequestParam(required = false) Integer os,
                                                   @RequestParam(required = false) Boolean isDownloaded) {
        return ResponseEntity.ok(CommonResult.success(cloudImageService.getList(pageable, keyword, os, isDownloaded)));
    }

    @DeleteMapping("/v1/{id}")
    public CommonResult<Boolean> delete(@PathVariable("id") String id) {
        cloudImageService.deleteById(id);
        return CommonResult.success(null);
    }

}