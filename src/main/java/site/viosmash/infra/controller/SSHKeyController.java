package site.viosmash.infra.controller;


import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.*;
import site.viosmash.controller.ssh.vo.SSHKeyRespVO;
import site.viosmash.service.ssh.SSHKeyService;
import viosmash.common.constants.api.ApiPath;
import viosmash.common.pojo.CommonResult;

@RequiredArgsConstructor
@RestController
@RequestMapping(ApiPath.COMPUTE_SERVICE_PATH + "/ssh-key")
@Tag(name = "SSH Key", description = "Endpoint for managing ssh key")
public class SSHKeyController {

    private final SSHKeyService sshKeyService;

    @PostMapping("/v1")
    @Operation(summary = "Create new ssh key pair")
    public CommonResult<Boolean> generateSSHKey(@RequestParam String name) {
        sshKeyService.createSSHKey(name);
        return CommonResult.success(true);
    }

    @GetMapping("/v1")
    @Operation(summary = "Get page ssh key")
    public CommonResult<Page<SSHKeyRespVO>> getPageSSHKey(@PageableDefault()Pageable pageable,
                                                          @RequestParam(value = "keyword", required = false) String keyword) {
        return CommonResult.success(sshKeyService.getList(pageable, keyword));
    }

    @Operation(summary = "get by id")
    @GetMapping("/v1/{id}")
    public CommonResult<SSHKeyRespVO> getById(@PathVariable("id") String id) {
        return CommonResult.success(sshKeyService.findById(id));
    }

    @DeleteMapping("/v1/{id}")
    @Operation(summary = "delete ssh key")
    public CommonResult<Boolean> delete(@PathVariable("id") String id) {
        sshKeyService.deleteSSHKey(id);
        return CommonResult.success(true);
    }
}