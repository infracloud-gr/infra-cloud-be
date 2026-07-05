package site.viosmash.infra.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.*;
import lombok.experimental.FieldDefaults;

@Data
@Entity
@Table(name = "activity_log")
@FieldDefaults(level = AccessLevel.PRIVATE)
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ActivityLog extends BaseEntity {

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
    private String deviceType;   // DESKTOP | MOBILE | TABLET | BOT | UNKNOWN

    @Column(name = "os_name", length = 50)
    private String osName;

    @Column(name = "browser_name", length = 50)
    private String browserName;
}
