package site.viosmash.infra.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.viosmash.infra.dto.request.ChangePasswordRequest;
import site.viosmash.infra.dto.request.ResetPasswordRequest;
import site.viosmash.infra.dto.request.UserCreateRequest;
import site.viosmash.infra.dto.response.UserResponse;
import site.viosmash.infra.entity.User;
import site.viosmash.infra.entity.UserOtp;
import site.viosmash.infra.repository.UserOtpRepository;
import site.viosmash.infra.repository.UserRepository;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.RoleType;
import site.viosmash.infra.util.enums.Status;

import java.security.SecureRandom;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class UserService {

    private final PasswordEncoder passwordEncoder;

    private final UserRepository userRepository;

    private final UserOtpRepository userOtpRepository;

    private final Util util;

    @Transactional
    public User create(UserCreateRequest req) {

        boolean isPresent = userRepository
                .findByEmail(req.getEmail())
                .isPresent();

        if (isPresent) {
            throw new IllegalArgumentException("Email đã tồn tại trong hệ thống");
        }

        User user = new User()
                .setEmail(req.getEmail().toLowerCase())
                .setPassword(passwordEncoder.encode(req.getPassword()))
                .setFullName(req.getFullName())
                .setRoleType(RoleType.USER.getValue())
                .setStatus(Status.ACTIVE.getValue());

        this.userRepository.save(user);
        return user;
    }

    public Page<UserResponse> getList(Pageable pageable, String keyword, Integer roleType, Integer status) {
        if (keyword != null) {
            keyword = "%" + keyword.toLowerCase() + "%";
        } else {
            keyword = "%%";
        }
        return userRepository.findAllByKeyword(pageable, keyword, roleType, status);
    }

    public void changePassword(ChangePasswordRequest req) {
        String userId = "";
        User user = userRepository.findById(userId).orElseThrow(() -> new IllegalArgumentException("not found user id: " + userId));

        if (!passwordEncoder.matches(req.getOldPassword(), user.getPassword())) {
            throw new IllegalArgumentException("Mật khẩu cũ không hợp lệ");
        }
        ;

        user.setPassword(passwordEncoder.encode(req.getNewPassword()));
        this.userRepository.save(user);
    }

    public String forgotPassword(String email) {
        User user = userRepository.findByEmail(email).orElse(null);
        assert user != null;
        if (user.getStatus() == Status.INACTIVE.getValue()) {
            throw new IllegalArgumentException("Tài khoản đã bị khóa, bạn không thể lấy lại mật khẩu.");
        }

        SecureRandom secureRandom = new SecureRandom();
        String otpCode = String.format("%06d", secureRandom.nextInt(1_000_000));

        UserOtp otp = new UserOtp().setOtp(otpCode)
                .setUserId(user.getId())
                .setExpiredAt(LocalDateTime.now().plusMinutes(5));

        userOtpRepository.save(otp);

        return "Chúng tôi đã gửi mã otp gồm 6 số tới email của bạn, vui lòng nhập tại đây để thực hiện đổi mật khẩu mới.";
    }

    public Boolean validateOtp(String otp) {
        UserOtp userOtp = userOtpRepository.findByOtp(otp)
                .orElseThrow(() -> new IllegalArgumentException("Mã otp không hợp lệ"));

        if (userOtp.getExpiredAt().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("Mã otp đã hết hạn");
        }
        return true;
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest req) {
        UserOtp userOtp = userOtpRepository.findByOtp(req.getOtp())
                .orElseThrow(() -> new IllegalArgumentException("Mã otp không hợp lệ"));

        User user = userRepository.findById(userOtp.getUserId()).orElseThrow(() -> new IllegalArgumentException("not found user id: " + userOtp.getUserId()));

        user.setPassword(passwordEncoder.encode(req.getPassword()));
        userOtpRepository.delete(userOtp);
    }
}