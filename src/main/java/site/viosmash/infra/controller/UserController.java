package site.viosmash.infra.controller;


import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.*;
import site.viosmash.controller.user.vo.ResetPasswordReqVO;
import site.viosmash.controller.user.vo.UserCreateReqVO;
import site.viosmash.controller.user.vo.UserRespVO;
import site.viosmash.service.UserService;
import viosmash.common.constants.api.ApiPath;
import viosmash.common.pojo.CommonResult;


@RestController
@RequiredArgsConstructor
@RequestMapping(ApiPath.IDENTITY_SERVICE_PATH + "/user")
@Tag(name = "User", description = "endpoint for managing users")
public class UserController {

    private final UserService userService;

    @PostMapping("/v1")
    @Operation(summary = "create new user")
    public CommonResult<?> createUser(@Valid @RequestBody UserCreateReqVO req) {
        userService.createUser(req);
        return CommonResult.success(null);
    }


    @GetMapping("/v1")
    public CommonResult<Page<UserRespVO>> getList(@PageableDefault() Pageable pageable,
                                                  @RequestParam(required = false) String keyword,
                                                  @RequestParam(required = false) Integer roleType,
                                                  @RequestParam(required = false) Integer status) {
        return CommonResult.success(userService.getList(pageable, keyword, roleType, status));
    }

    @PutMapping("/v1/password")
    @Operation(summary = "update password")
    public CommonResult<String> changePassword() {
        return null;
    }


    @PostMapping("/v1/forgot-password")
    @Operation(summary = "forgot password")
    public CommonResult<?> forgotPassword(@RequestParam("email") String email) {
        return CommonResult.success(userService.forgotPassword(email));
    }

    @PostMapping("/v1/validate-otp")
    @Operation(summary = "validate otp")
    public CommonResult<?> validateOtp(@RequestParam("otp") String otp) {
        return CommonResult.success(userService.validateOtp(otp));
    }

    @PostMapping("/v1/reset-password")
    @Operation(summary = "reset password")
    public CommonResult<?> updateNewPassword(@RequestBody ResetPasswordReqVO req) {
        userService.resetPassword(req);
        return CommonResult.success(null);
    }

    @GetMapping("/v1/me")
    public CommonResult<?> getCurrentUser() {
        return CommonResult.success(userService.getCurrentUser());
    }
}