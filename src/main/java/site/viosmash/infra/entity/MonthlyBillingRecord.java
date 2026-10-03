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
@Table(name = "monthly_billing_record", indexes = {
    @Index(name = "idx_mobr_user_month", columnList = "user_id, billing_month", unique = true)
})
@Accessors(chain = true)
public class MonthlyBillingRecord extends BaseEntity {

    @Column(name = "user_id", nullable = false, length = 36)
    private String userId;

    @Column(name = "billing_month", nullable = false)
    private LocalDateTime billingMonth;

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

    @Column(name = "vm_count", nullable = false)
    private Integer vmCount = 0;

    @Column(name = "billing_status", nullable = false, length = 30)
    private String billingStatus = "SUCCESS"; 
}
