package site.viosmash.infra.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import site.viosmash.infra.dto.response.CommonResult;
import site.viosmash.infra.service.FileService;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/file")
public class FileController {

    private final FileService fileService;

    @PostMapping("/v1/upload-multiple")
    public ResponseEntity<CommonResult<List<String>>> uploadMultiple(@RequestParam("files") MultipartFile[] files) {
        List<String> uploadedUrls = fileService.uploadMultiple(files);
        return ResponseEntity.ok(CommonResult.success(uploadedUrls));
    }
}
