package site.viosmash.infra.service;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import site.viosmash.infra.dto.request.ChangePasswordRequest;
import site.viosmash.infra.dto.request.ResetPasswordRequest;
import site.viosmash.infra.dto.request.UpdateProfileRequest;
import site.viosmash.infra.dto.request.UserCreateRequest;
import site.viosmash.infra.dto.response.UserResponse;
import site.viosmash.infra.entity.User;
import site.viosmash.infra.entity.UserOtp;
import site.viosmash.infra.repository.UserOtpRepository;
import site.viosmash.infra.repository.UserRepository;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.aspect.log.LogActivity;
import site.viosmash.infra.util.enums.Action;
import site.viosmash.infra.util.enums.Module;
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

    private final EmailService emailService;

    private final FileService fileService;

    private final Util util;

    @Value("${app.fe-base-url:http://localhost:3000}")
    private String feBaseUrl;

    @Transactional
    public User create(UserCreateRequest req) {
        boolean isEmpty = userRepository.findByEmailAndStatus(req.getEmail(), null).isEmpty();
        if (!isEmpty) {
            throw new IllegalArgumentException("Email đã tồn tại trong hệ thống");
        }

        User user = new User()
                .setEmail(req.getEmail().toLowerCase())
                .setPassword(passwordEncoder.encode(req.getPassword()))
                .setFullName(req.getFullName())
                .setRoleType(RoleType.USER.getValue())
                .setStatus(Status.INACTIVE.getValue());

        this.userRepository.save(user);

        String token = java.util.UUID.randomUUID().toString();
        UserOtp otp = new UserOtp().setOtp(token)
                .setUserId(user.getId())
                .setExpiredAt(LocalDateTime.now().plusHours(24));
        userOtpRepository.save(otp);

        java.util.Map<String, String> params = new java.util.HashMap<>();
        params.put("activationUrl", feBaseUrl + "/activate?token=" + token);
        params.put("subject", "Kích hoạt tài khoản");
        params.put("templateName", "activate-account.html");
        emailService.sendTemplatedEmail(user.getEmail(), params);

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

    @Transactional
    @LogActivity(action = Action.UPDATE, module = Module.USER, description = "Đổi mật khẩu tài khoản cá nhân")
    public void changePassword(ChangePasswordRequest req) {
        String userId = util.getUser().getId();
        User user = userRepository
                .findById(util.getUser().getId())
                .orElseThrow(() -> new IllegalArgumentException("not found user id: " + userId));

        if (!passwordEncoder.matches(req.getOldPassword(), user.getPassword())) {
            throw new IllegalArgumentException("Mật khẩu cũ không hợp lệ");
        }

        user.setPassword(passwordEncoder.encode(req.getNewPassword()));
        this.userRepository.save(user);
    }

    public String forgotPassword(String email) {
        User user = userRepository.findByEmailAndStatus(email, Status.ACTIVE.getValue()).orElse(null);

        if (user == null) {
            throw new IllegalArgumentException("Không tồn tại tài khoản.");
        }

        if (user.getStatus() != Status.ACTIVE.getValue()) {
            throw new IllegalArgumentException("Tài khoản đã bị khóa hoặc chưa kích hoạt, bạn không thể lấy lại mật khẩu.");
        }

        SecureRandom secureRandom = new SecureRandom();
        String otpCode = String.format("%06d", secureRandom.nextInt(1_000_000));

        UserOtp otp = new UserOtp().setOtp(otpCode)
                .setUserId(user.getId())
                .setExpiredAt(LocalDateTime.now().plusMinutes(5));

        userOtpRepository.save(otp);

        java.util.Map<String, String> params = new java.util.HashMap<>();
        params.put("otp", otpCode);
        params.put("subject", "Yêu cầu khôi phục mật khẩu");
        params.put("templateName", "forgot-password.html");
        emailService.sendTemplatedEmail(email, params);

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

    @Transactional
    public void activateAccount(String token) {
        UserOtp userOtp = userOtpRepository.findByOtp(token)
                .orElseThrow(() -> new IllegalArgumentException("Token không hợp lệ"));

        if (userOtp.getExpiredAt().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("Token đã hết hạn");
        }

        User user = userRepository.findById(userOtp.getUserId()).orElseThrow(() -> new IllegalArgumentException("User not found"));
        user.setStatus(Status.ACTIVE.getValue());
        userRepository.save(user);

        userOtpRepository.delete(userOtp);
    }

    @Transactional
    @LogActivity(action = Action.UPDATE, module = Module.USER, description = "Cập nhật thông tin hồ sơ cá nhân")
    public UserResponse updateProfile(UpdateProfileRequest req) {
        User entity = userRepository
                .findById(util.getUser().getId())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy thông tin tài khoản"));

        if (req.getFullName() != null && !req.getFullName().isBlank()) {
            entity.setFullName(req.getFullName().trim());
        }

        if (req.getPhone() != null) {
            entity.setPhone(req.getPhone().trim());
        }

        if (req.getAvatar() != null) {
            entity.setAvatar(req.getAvatar().trim());
        }

        if (req.getAddress() != null) {
            entity.setAddress(req.getAddress().trim());
        }

        if (req.getBio() != null) {
            entity.setBio(req.getBio().trim());
        }

        if (req.getDepartment() != null) {
            entity.setDepartment(req.getDepartment().trim());
        }

        if (req.getPosition() != null) {
            entity.setPosition(req.getPosition().trim());
        }

        entity.setDateOfBirth(req.getDateOfBirth());

        if (req.getGender() != null) {
            entity.setGender(req.getGender().trim());
        }

        User saved = userRepository.save(entity);
        return UserResponse.fromEntity(saved);
    }

    @Transactional
    @LogActivity(action = Action.UPDATE, module = Module.USER, description = "Cập nhật ảnh đại diện cá nhân")
    public UserResponse updateAvatar(MultipartFile file) {
        User entity = userRepository
                .findById(util.getUser().getId())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy thông tin tài khoản"));

        String avatarUrl = fileService.uploadSingleImage(file);
        entity.setAvatar(avatarUrl);
        User saved = userRepository.save(entity);
        return UserResponse.fromEntity(saved);
    }

    public UserResponse getCurrentUser() {
        User user = util.getUser();
        User entity = userRepository.findById(user.getId()).orElse(user);
        return UserResponse.fromEntity(entity);
    }
}