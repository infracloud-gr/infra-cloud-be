package site.viosmash.infra.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

@Data
@Entity
@Accessors(chain = true)
@Table(name = "user_otp")
public class UserOtp extends BaseEntity {

    @Column(name = "user_id")
    private String userId;

    private String otp;

    @Column(name = "expired_at")
    private LocalDateTime expiredAt;
}