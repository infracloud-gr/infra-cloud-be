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
@Table(name = "topup_order", indexes = {
    @Index(name = "idx_topup_order_code", columnList = "order_code", unique = true),
    @Index(name = "idx_topup_user_status", columnList = "user_id, order_status")
})
@Accessors(chain = true)
public class TopupOrder extends BaseEntity {

    @Column(name = "order_code", nullable = false, unique = true)
    private Long orderCode;

    @Column(name = "user_id", nullable = false, length = 36)
    private String userId;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(name = "order_status", nullable = false, length = 30)
    private String orderStatus = "PENDING"; // PENDING, SUCCESS, CANCELLED

    @Column(name = "checkout_url", length = 1000)
    private String checkoutUrl;

    @Column(name = "qr_code", length = 1000)
    private String qrCode;

    // Reconciliation data from PayOS webhook
    @Column(name = "counter_account_bank_id", length = 50)
    private String counterAccountBankId;

    @Column(name = "counter_account_name", length = 100)
    private String counterAccountName;

    @Column(name = "counter_account_number", length = 50)
    private String counterAccountNumber;

    @Column(name = "payment_link_id", length = 100)
    private String paymentLinkId;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;
}
