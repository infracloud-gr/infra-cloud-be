package site.viosmash.infra.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = "wallet_transaction", indexes = {
    @Index(name = "idx_wtx_user_id", columnList = "user_id"),
    @Index(name = "idx_wtx_created_at", columnList = "created_at"),
    @Index(name = "idx_wtx_ref_id", columnList = "reference_id")
})
@Accessors(chain = true)
public class WalletTransaction extends BaseEntity {

    @Column(name = "user_id", nullable = false, length = 36)
    private String userId;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount; // Positive for credit (+), negative for charge (-)

    @Column(name = "balance_before", nullable = false, precision = 19, scale = 4)
    private BigDecimal balanceBefore;

    @Column(name = "balance_after", nullable = false, precision = 19, scale = 4)
    private BigDecimal balanceAfter;

    @Column(name = "transaction_type", nullable = false, length = 30)
    private String transactionType; // TOPUP_PAYOS, HOURLY_CHARGE, REFUND, MANUAL_ADJUST

    @Column(name = "reference_id", length = 100)
    private String referenceId; // orderCode or billing record ID

    @Column(length = 500)
    private String description;
}
