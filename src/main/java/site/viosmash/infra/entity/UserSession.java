package site.viosmash.infra.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

@Data
@Table(name = "user_session")
@Entity
@Accessors(chain = true)
public class UserSession extends BaseEntity {

    @Column(name = "user_id")
    private String userId;

    @Column(name = "logged_in_at")
    private LocalDateTime loggedInAt;

    @Column(unique = true, name = "refresh_jti")
    private String refreshJti;

    @Column(name = "access_jti")
    private String accessJti;

    private Boolean revoked;

    @Column(name = "remote_ip")
    private String remoteIp;

    @Column(name = "user_agent")
    private String userAgent;

    private int status;
}