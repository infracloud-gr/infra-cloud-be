package site.viosmash.infra.controller;


import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import site.viosmash.infra.dto.request.ChangePasswordRequest;
import site.viosmash.infra.dto.request.ResetPasswordRequest;
import site.viosmash.infra.dto.request.UpdateProfileRequest;
import site.viosmash.infra.dto.request.UserCreateRequest;
import site.viosmash.infra.dto.response.CommonResult;
import site.viosmash.infra.service.UserService;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/user")
public class UserController {

    private final UserService userService;

    @PostMapping("/v1")
    public ResponseEntity<CommonResult<?>> create(@Valid @RequestBody UserCreateRequest req) {
        userService.create(req);
        return ResponseEntity.ok(CommonResult.success(null));
    }

    @GetMapping("/v1")
    public ResponseEntity<CommonResult<?>> getList(@PageableDefault() Pageable pageable,
                                                   @RequestParam(required = false) String keyword,
                                                   @RequestParam(required = false) Integer roleType,
                                                   @RequestParam(required = false) Integer status) {
        return ResponseEntity.ok(CommonResult.success(userService.getList(pageable, keyword, roleType, status)));
    }

    @PutMapping("/v1/profile")
    public ResponseEntity<CommonResult<?>> updateProfile(@Valid @RequestBody UpdateProfileRequest req) {
        return ResponseEntity.ok(CommonResult.success(userService.updateProfile(req)));
    }

    @PostMapping("/v1/avatar")
    public ResponseEntity<CommonResult<?>> updateAvatar(@RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok(CommonResult.success(userService.updateAvatar(file)));
    }

    @PutMapping("/v1/password")
    public ResponseEntity<CommonResult<?>> changePassword(@Valid @RequestBody ChangePasswordRequest req) {
        userService.changePassword(req);
        return ResponseEntity.ok(CommonResult.success(true));
    }

    @PostMapping("/v1/reset-password")
    public ResponseEntity<CommonResult<?>> updateNewPassword(@RequestBody ResetPasswordRequest req) {
        userService.resetPassword(req);
        return ResponseEntity.ok(CommonResult.success(null));
    }

    @PostMapping("/v1/activate")
    public ResponseEntity<CommonResult<?>> activateAccount(@RequestParam("token") String token) {
        userService.activateAccount(token);
        return ResponseEntity.ok(CommonResult.success(null));
    }

    @GetMapping("/v1/me")
    public ResponseEntity<CommonResult<?>> getCurrentUser() {
        return ResponseEntity.ok(CommonResult.success(userService.getCurrentUser()));
    }
}