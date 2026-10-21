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
@Table(name = "hourly_billing_record", indexes = {
    @Index(name = "idx_hbr_user_hour", columnList = "user_id, billing_hour", unique = true)
})
@Accessors(chain = true)
public class HourlyBillingRecord extends BaseEntity {

    @Column(name = "user_id", nullable = false, length = 36)
    private String userId;

    @Column(name = "billing_hour", nullable = false)
    private LocalDateTime billingHour;

    @Column(name = "compute_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal computeAmount;

    @Column(name = "storage_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal storageAmount;

    @Column(name = "total_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal totalAmount;

    @Column(name = "running_vm_seconds", nullable = false)
    private Long runningVmSeconds;

    @Column(name = "total_storage_gb", nullable = false)
    private Long totalStorageGb;

    /** Số lượng VM đã tham gia tính cước trong khung giờ này. */
    @Column(name = "vm_count", nullable = false)
    private Integer vmCount = 0;

    @Column(name = "billing_status", nullable = false, length = 30)
    private String billingStatus = "SUCCESS"; // SUCCESS, INSUFFICIENT_FUNDS
}
