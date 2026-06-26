package site.viosmash.infra.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import site.viosmash.infra.dto.response.CommonResult;
import site.viosmash.infra.service.CloudImageService;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/cloud-image")
public class CloudImageController {

    private final CloudImageService cloudImageService;

    @GetMapping("/v1")
    public ResponseEntity<CommonResult<?>> getList(@PageableDefault() Pageable pageable,
                                                   @RequestParam(required = false) String keyword,
                                                   @RequestParam(required = false) Integer os) {
        return ResponseEntity.ok(CommonResult.success(cloudImageService.getList(pageable, keyword, os)));
    }
}