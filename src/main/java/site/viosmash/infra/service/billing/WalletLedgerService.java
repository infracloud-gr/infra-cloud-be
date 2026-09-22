package site.viosmash.infra.service.billing;

import jakarta.persistence.OptimisticLockException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.viosmash.infra.entity.UserWallet;
import site.viosmash.infra.entity.WalletTransaction;
import site.viosmash.infra.exception.ServiceException;
import site.viosmash.infra.repository.UserWalletRepository;
import site.viosmash.infra.repository.WalletTransactionRepository;
import site.viosmash.infra.util.enums.TransactionType;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
@Slf4j
public class WalletLedgerService {

    private final UserWalletRepository walletRepo;
    private final WalletTransactionRepository walletTxRepo;

    /**
     * Get existing wallet or initialize a new active wallet with 0 VND balance
     */
    @Transactional
    public UserWallet getOrCreateWallet(String userId) {
        return walletRepo.findByUserId(userId).orElseGet(() -> {
            UserWallet newWallet = new UserWallet()
                    .setUserId(userId)
                    .setBalance(BigDecimal.ZERO)
                    .setCurrency("VND")
                    .setWalletStatus("ACTIVE");
            return walletRepo.save(newWallet);
        });
    }

    /**
     * Deduct funds with automatic optimistic locking retry
     */
    @Retryable(
        retryFor = { ObjectOptimisticLockingFailureException.class, OptimisticLockException.class },
        maxAttempts = 5,
        backoff = @Backoff(delay = 100, multiplier = 2)
    )
    @Transactional
    public UserWallet deductFundsWithRetry(String userId, BigDecimal amount, String refId, String description) {
        UserWallet wallet = walletRepo.findByUserId(userId)
                .orElseThrow(() -> new ServiceException("Không tìm thấy ví của user: " + userId));

        BigDecimal balanceBefore = wallet.getBalance();
        BigDecimal balanceAfter = balanceBefore.subtract(amount);

        WalletTransaction tx = new WalletTransaction()
                .setUserId(userId)
                .setAmount(amount.negate())
                .setBalanceBefore(balanceBefore)
                .setBalanceAfter(balanceAfter)
                .setType(TransactionType.HOURLY_CHARGE.getValue())
                .setReferenceId(refId)
                .setDescription(description);
        walletTxRepo.save(tx);

        wallet.setBalance(balanceAfter);
        return walletRepo.save(wallet);
    }

    /**
     * Credit funds with automatic retry and account reactivation if suspended
     */
    @Retryable(
        retryFor = { ObjectOptimisticLockingFailureException.class, OptimisticLockException.class },
        maxAttempts = 5,
        backoff = @Backoff(delay = 100, multiplier = 2)
    )
    @Transactional
    public UserWallet creditFundsWithRetry(String userId, BigDecimal amount, String refId, String description) {
        UserWallet wallet = walletRepo.findByUserId(userId)
                .orElseGet(() -> new UserWallet().setUserId(userId).setBalance(BigDecimal.ZERO).setCurrency("VND").setWalletStatus("ACTIVE"));

        BigDecimal balanceBefore = wallet.getBalance() != null ? wallet.getBalance() : BigDecimal.ZERO;
        BigDecimal balanceAfter = balanceBefore.add(amount);

        WalletTransaction tx = new WalletTransaction()
                .setUserId(userId)
                .setAmount(amount)
                .setBalanceBefore(balanceBefore)
                .setBalanceAfter(balanceAfter)
                .setType(TransactionType.TOPUP_PAYOS.getValue())
                .setReferenceId(refId)
                .setDescription(description);
        walletTxRepo.save(tx);

        wallet.setBalance(balanceAfter);
        if ("SUSPENDED".equals(wallet.getWalletStatus()) && balanceAfter.compareTo(BigDecimal.ZERO) > 0) {
            wallet.setWalletStatus("ACTIVE");
            log.info("Ví của user {} đã được kích hoạt lại trạng thái ACTIVE sau khi nạp tiền.", userId);
        }
        return walletRepo.save(wallet);
    }
}
