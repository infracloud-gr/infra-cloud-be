package site.viosmash.infra.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import site.viosmash.infra.entity.UserOtp;

import java.util.Optional;

public interface UserOtpRepository extends JpaRepository<UserOtp, String> {
    Optional<UserOtp> findByOtp(String otp);
}