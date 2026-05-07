package site.viosmash.infra.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import site.viosmash.infra.dto.response.CommonResult;
import site.viosmash.infra.service.SSHKeyService;

@RequiredArgsConstructor
@RestController
@RequestMapping("/api/ssh-key")
public class SSHKeyController {

    private final SSHKeyService sshKeyService;

    @PostMapping("/v1")
    public ResponseEntity<CommonResult<?>> create(@RequestParam String name) throws IllegalAccessException {
        sshKeyService.create(name);
        return ResponseEntity.ok(CommonResult.success(true));
    }

    @GetMapping("/v1")
    public ResponseEntity<CommonResult<?>> getList(@PageableDefault() Pageable pageable,
                                   @RequestParam(value = "keyword", required = false) String keyword) {
        return ResponseEntity.ok(CommonResult.success(sshKeyService.getList(pageable, keyword)));
    }

    @GetMapping("/v1/{id}")
    public ResponseEntity<CommonResult<?>> getById(@PathVariable("id") String id) {
        return ResponseEntity.ok(CommonResult.success(sshKeyService.findById(id)));
    }

    @DeleteMapping("/v1/{id}")
    public ResponseEntity<CommonResult<?>> delete(@PathVariable("id") String id) {
        sshKeyService.deleteSSHKey(id);
        return ResponseEntity.ok(CommonResult.success(null));
    }
}