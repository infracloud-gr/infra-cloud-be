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
import org.springframework.transaction.annotation.Transactional;
import site.viosmash.infra.dto.request.AuthLoginRequest;
import site.viosmash.infra.dto.response.AuthResponse;
import site.viosmash.infra.dto.response.UserSessionResponse;
import site.viosmash.infra.entity.User;
import site.viosmash.infra.entity.UserSession;
import site.viosmash.infra.repository.UserRepository;
import site.viosmash.infra.repository.UserSessionRepository;
import site.viosmash.infra.util.enums.JwtClaims;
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

    public AuthResponse login(AuthLoginRequest loginRequest, HttpServletRequest request) {
        User user = userRepository.findByEmail(loginRequest.getUsername()).orElse(null);

        if(user == null || !passwordEncoder.matches(loginRequest.getPassword(), user.getPassword())) {
            throw new IllegalArgumentException("Tai khoan không hợp lệ, vui lòng nhập lại.");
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
                .setAccessJti((String) jwtService.extractClaim(JwtClaims.ID_TOKEN, accessToken))
                .setRefreshJti((String) jwtService.extractClaim(JwtClaims.ID_TOKEN, refreshToken));

        this.userSessionRepository.save(session);

        return new AuthResponse(accessToken, refreshToken, user);
    }

    private String buildRefreshToken(User user) {
        String idToken = UUID.randomUUID().toString();
        Map<String, Object> claimsProperties = new HashMap<>();
        claimsProperties.put(JwtClaims.ID_TOKEN, idToken);
        claimsProperties.put(JwtClaims.EXPIRED, System.currentTimeMillis() + refreshToken);
        claimsProperties.put(JwtClaims.SUB, user.getId());
        return this.jwtService.generateToken(claimsProperties);
    }

    private String buildAccessToken(User user, String refreshToken) {

        String idToken = UUID.randomUUID().toString();

        Map<String, Object> claimsProperties = new HashMap<>();
        claimsProperties.put(JwtClaims.ID_TOKEN, idToken);
        claimsProperties.put(JwtClaims.EMAIL, user.getEmail());
        claimsProperties.put(JwtClaims.EXPIRED, System.currentTimeMillis() + accessToken);
        claimsProperties.put(JwtClaims.SUB, user.getId());
        claimsProperties.put(JwtClaims.PREFERRED_NAME, user.getFullName());
        claimsProperties.put(JwtClaims.REFRESH_TOKEN, refreshToken);
        claimsProperties.put(JwtClaims.ROLE_TYPE, user.getRoleType());
        return this.jwtService.generateToken(claimsProperties);
    }

    public AuthResponse refreshAccessToken(String refreshToken, HttpServletRequest request) {

        if(System.currentTimeMillis() > (Long)jwtService.extractClaim(JwtClaims.EXPIRED, refreshToken)) {
            throw new BadCredentialsException("Refresh token invalid");
        }

        UserSession session = userSessionRepository
                .findByRefreshJti((String) jwtService.extractClaim(JwtClaims.ID_TOKEN, refreshToken))
                .orElseThrow(() -> new BadCredentialsException("Refresh token invalid"));


        if(session.getRevoked() || session.getStatus() == Status.INACTIVE.getValue()) {
            throw new BadCredentialsException("Refresh token invalid");
        }


        User user = userRepository.findById(session.getUserId()).orElseThrow(() -> new IllegalArgumentException("not found user id: " + session.getUserId()));

        String accessToken = buildAccessToken(user, refreshToken);

        return new AuthResponse(accessToken, refreshToken, user);
    }

    @Transactional
    public void logout(String accessToken) {

        /**
         * using blacklist to restrict access token(not implemented yet)
         */
        String refreshToken = (String)jwtService.extractClaim(JwtClaims.REFRESH_TOKEN, accessToken);
        Long userId = null;
//        userSessionRepository.updateRevokedByRefreshTokenId(refreshTokenId, true);
    }

    public Page<UserSessionResponse> getList(Pageable pageable, String keyword, Integer status) {
        String userId = null;
        if(keyword != null) {
            keyword = "%" + keyword.toLowerCase() + "%";
        } else {
            keyword = "%%";
        }
        return userSessionRepository.findAllByKeyword(pageable, userId, keyword, status);
    }

    public UserSessionResponse checkToken(String accessToken) {
        if(jwtService.isExpired(accessToken)) return null;

        String userId = (String)jwtService.extractClaim(JwtClaims.SUB, accessToken);
        String id = (String)jwtService.extractClaim(JwtClaims.ID_TOKEN, accessToken);
        UserSessionResponse userSession = userSessionRepository.findByUserAndAccessJtiAndRevoked(userId, id, false);

        return userSession;
    }
}