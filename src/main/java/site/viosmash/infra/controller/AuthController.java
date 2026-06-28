package site.viosmash.infra.controller;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import site.viosmash.infra.dto.request.AuthLoginRequest;
import site.viosmash.infra.dto.response.AuthResponse;
import site.viosmash.infra.dto.response.CommonResult;
import site.viosmash.infra.service.AuthService;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/v1/login")
    public ResponseEntity<CommonResult<?>> login(@RequestBody AuthLoginRequest req, HttpServletRequest request) {
        AuthResponse response = authService.login(req, request);
        return ResponseEntity.ok(CommonResult.success(response));
    }

    @GetMapping("/v1/refresh-token")
    public ResponseEntity<CommonResult<?>> refresh(@RequestParam("refreshToken") String refreshToken, HttpServletRequest request) {
        AuthResponse response = authService.refreshAccessToken(refreshToken, request);
        return ResponseEntity.ok(CommonResult.success(response));
    }

    @PostMapping("/v1/logout")
    public ResponseEntity<CommonResult<?>> logout(HttpServletRequest request) {
        String accessToken = request.getHeader("Authorization").substring(7);
        return ResponseEntity.ok(CommonResult.success(null));
    }

    @GetMapping("/v1/sessions")
    public ResponseEntity<CommonResult<?>> getList(@PageableDefault() Pageable pageable,
                                                   @RequestParam(required = false) String keyword,
                                                   @RequestParam(required = false) Integer status) {
        return ResponseEntity.ok(CommonResult.success(authService.getList(pageable, keyword, status)));
    }
}