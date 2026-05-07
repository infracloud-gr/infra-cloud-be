package site.viosmash.infra.controller;


import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import site.viosmash.infra.dto.request.ResetPasswordRequest;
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

    @PutMapping("/v1/password")
    public ResponseEntity<CommonResult<?>> changePassword() {
        return null;
    }


    @PostMapping("/v1/forgot-password")
    public ResponseEntity<CommonResult<?>> forgotPassword(@RequestParam("email") String email) {
        return ResponseEntity.ok(CommonResult.success(userService.forgotPassword(email)));
    }

    @PostMapping("/v1/validate-otp")
    public ResponseEntity<CommonResult<?>> validateOtp(@RequestParam("otp") String otp) {
        return ResponseEntity.ok(CommonResult.success(userService.validateOtp(otp)));
    }

    @PostMapping("/v1/reset-password")
    public ResponseEntity<CommonResult<?>> updateNewPassword(@RequestBody ResetPasswordRequest req) {
        userService.resetPassword(req);
        return ResponseEntity.ok(CommonResult.success(null));
    }

    @GetMapping("/v1/me")
    public ResponseEntity<CommonResult<?>> getCurrentUser() {
        return null;
    }
}