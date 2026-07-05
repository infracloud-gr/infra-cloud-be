package site.viosmash.infra.service;

import jakarta.servlet.http.HttpServletRequest;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import site.viosmash.infra.dto.request.AuthLoginRequest;
import site.viosmash.infra.dto.response.AuthResponse;
import site.viosmash.infra.dto.response.UserSessionResponse;
import site.viosmash.infra.entity.User;
import site.viosmash.infra.entity.UserSession;
import site.viosmash.infra.repository.UserRepository;
import site.viosmash.infra.repository.UserSessionRepository;
import site.viosmash.infra.util.aspect.log.LogActivity;
import site.viosmash.infra.util.enums.Action;
import site.viosmash.infra.util.enums.Constant;
import site.viosmash.infra.util.enums.Module;
import site.viosmash.infra.util.enums.Status;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;


@Service
@RequiredArgsConstructor
public class AuthService {

    @Getter
    private final UserRepository userRepository;

    private final UserSessionRepository userSessionRepository;

    private final PasswordEncoder passwordEncoder;

    private final JwtService jwtService;

    @Getter
    @Value("${jwt.access-token}")
    private Long accessToken;

    @Getter
    @Value("${jwt.refresh-token}")
    private Long refreshToken;

    @LogActivity(action = Action.LOGIN, module = Module.AUTH, description = "Đăng nhập hệ thống")
    public AuthResponse login(AuthLoginRequest loginRequest, HttpServletRequest request) {
        User user = userRepository.findByEmailAndStatus(loginRequest.getUsername(), null).orElse(null);

        if (user != null && user.getStatus() == Status.INACTIVE.getValue()) {
            throw new BadCredentialsException("Tài khoản của bạn chưa được kích hoạt, vui lòng kích hoạt để sử dụng");
        }

        if (user == null || !passwordEncoder.matches(loginRequest.getPassword(), user.getPassword())) {
            throw new BadCredentialsException("Tài khoản không hợp lệ, vui lòng nhập lại.");
        }

        String refreshToken = buildRefreshToken(user);
        String accessToken = buildAccessToken(user, refreshToken);

        String currentIp = request.getRemoteAddr();
        String currentAgent = request.getHeader("User-Agent");

        UserSession session = new UserSession()
                .setUserId(user.getId())
                .setLoggedInAt(LocalDateTime.now())
                .setStatus(Status.ACTIVE.getValue())
                .setRemoteIp(currentIp)
                .setUserAgent(currentAgent)
                .setRevoked(false)
                .setAccessJti((String) jwtService.extractClaim(Constant.ID_TOKEN, accessToken))
                .setRefreshJti((String) jwtService.extractClaim(Constant.ID_TOKEN, refreshToken));

        this.userSessionRepository.save(session);

        return new AuthResponse(accessToken, refreshToken, user);
    }

    private String buildRefreshToken(User user) {
        String idToken = UUID.randomUUID().toString();
        Map<String, Object> claimsProperties = new HashMap<>();
        claimsProperties.put(Constant.ID_TOKEN, idToken);
        claimsProperties.put(Constant.EXPIRED, System.currentTimeMillis() + refreshToken);
        claimsProperties.put(Constant.SUB, user.getId());
        return this.jwtService.generateToken(claimsProperties);
    }

    private String buildAccessToken(User user, String refreshToken) {

        String idToken = UUID.randomUUID().toString();

        Map<String, Object> claimsProperties = new HashMap<>();
        claimsProperties.put(Constant.ID_TOKEN, idToken);
        claimsProperties.put(Constant.EMAIL, user.getEmail());
        claimsProperties.put(Constant.EXPIRED, System.currentTimeMillis() + accessToken);
        claimsProperties.put(Constant.SUB, user.getId());
        claimsProperties.put(Constant.PREFERRED_NAME, user.getFullName());
        claimsProperties.put(Constant.REFRESH_TOKEN, refreshToken);
        claimsProperties.put(Constant.ROLE_TYPE, user.getRoleType());
        return this.jwtService.generateToken(claimsProperties);
    }

    public AuthResponse refreshAccessToken(String refreshToken, HttpServletRequest request) {

        if (System.currentTimeMillis() > (Long) jwtService.extractClaim(Constant.EXPIRED, refreshToken)) {
            throw new BadCredentialsException("Refresh token invalid");
        }

        UserSession session = userSessionRepository
                .findByRefreshJti((String) jwtService.extractClaim(Constant.ID_TOKEN, refreshToken))
                .orElseThrow(() -> new BadCredentialsException("Refresh token invalid"));

        if (session.getRevoked() || session.getStatus() == Status.INACTIVE.getValue()) {
            throw new BadCredentialsException("Refresh token invalid");
        }

        User user = userRepository.findById(session.getUserId()).orElseThrow(() -> new IllegalArgumentException("not found user id: " + session.getUserId()));
        String accessToken = buildAccessToken(user, refreshToken);

        return new AuthResponse(accessToken, refreshToken, user);
    }

    public Page<UserSessionResponse> getList(Pageable pageable, String keyword, Integer status) {
        String userId = null;
        if (keyword != null) {
            keyword = "%" + keyword.toLowerCase() + "%";
        } else {
            keyword = "%%";
        }
        return userSessionRepository.findAllByKeyword(pageable, userId, keyword, status);
    }

    public UserSessionResponse checkToken(String accessToken) {
        if (jwtService.isExpired(accessToken)) return null;

        String userId = (String) jwtService.extractClaim(Constant.SUB, accessToken);
        String id = (String) jwtService.extractClaim(Constant.ID_TOKEN, accessToken);
        UserSessionResponse userSession = userSessionRepository.findByUserAndAccessJtiAndRevoked(userId, id, false);

        return userSession;
    }
}