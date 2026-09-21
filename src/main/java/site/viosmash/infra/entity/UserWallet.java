package site.viosmash.infra.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = "user_wallet", indexes = {
    @Index(name = "idx_wallet_user_id", columnList = "user_id", unique = true),
    @Index(name = "idx_wallet_status", columnList = "wallet_status")
})
@Accessors(chain = true)
public class UserWallet extends BaseEntity {

    @Column(name = "user_id", nullable = false, unique = true, length = 36)
    private String userId;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal balance = BigDecimal.ZERO;

    @Column(nullable = false, length = 10)
    private String currency = "VND";

    @Column(name = "wallet_status", nullable = false, length = 30)
    private String walletStatus = "ACTIVE";

    @Version
    private Long version;

    @Column(name = "last_low_balance_warned_at")
    private LocalDateTime lastLowBalanceWarnedAt;
}
