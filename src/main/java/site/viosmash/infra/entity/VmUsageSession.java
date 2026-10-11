package site.viosmash.infra.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = "vm_usage_session", indexes = {
    @Index(name = "idx_vus_user_status", columnList = "user_id, session_status"),
    @Index(name = "idx_vus_vm_time", columnList = "vm_id, started_at, stopped_at")
})
@Accessors(chain = true)
public class VmUsageSession extends BaseEntity {

    @Column(name = "vm_id", nullable = false, length = 36)
    private String vmId;

    @Column(name = "user_id", nullable = false, length = 36)
    private String userId;

    @Column(name = "server_id", nullable = false, length = 36)
    private String serverId;

    @Column(nullable = false)
    private Integer vcpu;

    @Column(name = "ram_gb", nullable = false)
    private Integer ramGb;

    @Column(name = "root_disk_gb", nullable = false)
    private Integer rootDiskGb;

    /**
     * Snapshot giá VND/giờ của flavor tại thời điểm session bắt đầu.
     * Đảm bảo tính đúng giá dù flavor sau này thay đổi.
     */
    @Column(name = "price", nullable = false, precision = 19, scale = 4)
    private BigDecimal price = BigDecimal.ZERO;

    @Column(name = "billing_type")
    private Integer billingType;

    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    @Column(name = "stopped_at")
    private LocalDateTime stoppedAt;

    @Column(name = "duration_seconds")
    private Long durationSeconds;

    @Column(name = "session_status", nullable = false, length = 20)
    private String sessionStatus = "RUNNING"; // RUNNING, CLOSED

    @Column(name = "is_final")
    private Boolean isFinal = Boolean.FALSE;

    @Column(name = "is_last_charge")
    private Boolean isLastCharge = Boolean.FALSE;
}
