package site.viosmash.infra.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WalletResponse {

    private String userId;

    private BigDecimal balance;

    private String currency;

    private String walletStatus;

    private BigDecimal burnRatePerHour;

    private Double hoursRemaining;

    private Boolean isLowBalance;

    private LocalDateTime lastLowBalanceWarnedAt;
}
