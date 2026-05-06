package site.viosmash.infra.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.*;
import site.viosmash.controller.cloudImage.vo.CloudImageCreateReqVO;
import site.viosmash.controller.cloudImage.vo.CloudImageRespVO;
import site.viosmash.dal.dataobject.CloudImage;
import site.viosmash.service.CloudImageService;
import viosmash.common.constants.api.ApiPath;
import viosmash.common.pojo.CommonResult;

@RestController
@RequiredArgsConstructor
@Tag(name = "Cloud Image", description = "endpoint for managing cloud image operating system")
@RequestMapping(ApiPath.STORAGE_SERVICE_PATH + "/cloud-image")
public class CloudImageController {

    private final CloudImageService cloudImageService;

    @PostMapping("/v1")
    @Operation(summary = "create cloud image")
    public CommonResult<String> createCloudImage(@Valid @RequestBody CloudImageCreateReqVO req) {
        CloudImage cloudImage = cloudImageService.create(req);
        return CommonResult.success(cloudImage.getId());
    }

    @GetMapping("/v1")
    @Operation(summary = "get page cloud image")
    public CommonResult<Page<CloudImageRespVO>> getList(@PageableDefault()Pageable pageable,
                                                        @RequestParam(required = false) String keyword,
                                                        @RequestParam(required = false) Integer os,
                                                        @RequestParam(required = false) Boolean isDownloaded) {
        return CommonResult.success(cloudImageService.getList(pageable, keyword, os, isDownloaded));
    }

    @DeleteMapping("/v1/{id}")
    @Operation(summary = "delete cloud image")
    public CommonResult<Boolean> deleteCloudImage(@PathVariable("id") String id) {
        cloudImageService.deleteById(id);
        return CommonResult.success(true);
    }

}