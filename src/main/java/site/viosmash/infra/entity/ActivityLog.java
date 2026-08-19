package site.viosmash.infra.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Index;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.Accessors;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Entity
@Table(name = "activity_log", indexes = {
    @Index(name = "idx_activity_log_created_at", columnList = "created_at DESC"),
    @Index(name = "idx_activity_log_module_action", columnList = "module, action"),
    @Index(name = "idx_activity_log_user_status", columnList = "created_user, status")
})
@FieldDefaults(level = AccessLevel.PRIVATE)
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ActivityLog {

    @Id
    @Builder.Default
    String id = UUID.randomUUID().toString();

    int module;

    int action;

    @Column(name = "ip_address")
    String ipAddress;

    @Column(name = "user_agent")
    String userAgent;

    String description;

    @Column(name = "error_message")
    String errorMessage;

    @Column(name = "device_type", length = 20)
    String deviceType;   // DESKTOP | MOBILE | TABLET | BOT | UNKNOWN

    @Column(name = "os_name", length = 50)
    String osName;

    @Column(name = "browser_name", length = 50)
    String browserName;

    @Column(name = "created_user")
    String createdUser;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "payload_before", columnDefinition = "json")
    String payloadBefore;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "payload_after", columnDefinition = "json")
    String payloadAfter;

    @Column(name = "created_at")
    @Builder.Default
    LocalDateTime createdAt = LocalDateTime.now();

    int status;
}
