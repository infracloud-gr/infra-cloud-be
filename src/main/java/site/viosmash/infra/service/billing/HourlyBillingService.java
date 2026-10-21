package site.viosmash.infra.service.billing;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.viosmash.infra.entity.UserWallet;
import site.viosmash.infra.entity.VirtualMachine;
import site.viosmash.infra.entity.VmUsageSession;
import site.viosmash.infra.repository.*;
import site.viosmash.infra.service.EmailService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class HourlyBillingService {

    UserWalletRepository walletRepo;

    UserRepository userRepo;

    VirtualMachineRepository vmRepo;

    VolumeRepository volumeRepo;

    PricingHistoryRepository pricingRepo;

    VmUsageSessionRepository vmUsageSessionRepo;

    EmailService emailService;

    /**
     * Tính burn rate hiện tại (VND/giờ) của user:
     * <ul>
     *   <li>Compute: tổng {@code pricePerHour} của tất cả RUNNING sessions (VM đang bật)</li>
     *   <li>Storage: storageGbPriceHour × tổng GB disk (24/7)</li>
     * </ul>
     */
    public BigDecimal calculateCurrentBurnRate(String userId) {
        // Compute: lấy từ các VmUsageSession đang RUNNING — dùng snapshot pricePerHour
        List<VmUsageSession> runningSessions = vmUsageSessionRepo.findAllByUserIdAndSessionStatus(userId, "RUNNING");
        BigDecimal computeRatePerHour = runningSessions.stream()
                .map(VmUsageSession::getPrice)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Storage: 24/7 cho tất cả VM chưa xóa + volumes
        BigDecimal storageGbPriceHour = pricingRepo.findCurrentPricing(LocalDateTime.now())
                .map(p -> p.getStorageGbPriceHour())
                .orElse(new BigDecimal("2.0000"));

        List<VirtualMachine> allVms = vmRepo.findAllByCreatedUserAndStatusNot(userId, -1);
        long rootDiskGb = allVms.stream()
                .filter(vm -> vm.getRootDisk() != null)
                .mapToLong(VirtualMachine::getRootDisk)
                .sum();
        Long volumeDiskGb = volumeRepo.sumSizeGbByUser(userId);
        long totalDiskGb = rootDiskGb + (volumeDiskGb != null ? volumeDiskGb : 0L);

        BigDecimal storageRatePerHour = storageGbPriceHour.multiply(BigDecimal.valueOf(totalDiskGb));

        return computeRatePerHour.add(storageRatePerHour).setScale(4, RoundingMode.HALF_UP);
    }

    /**
     * Tính số giờ còn lại dựa trên số dư ví và burn rate hiện tại.
     */
    public double calculateHoursRemaining(BigDecimal balance, BigDecimal burnRate) {
        if (burnRate == null || burnRate.compareTo(BigDecimal.ZERO) <= 0) {
            return 9999.0;
        }
        if (balance == null || balance.compareTo(BigDecimal.ZERO) <= 0) {
            return 0.0;
        }
        return balance.divide(burnRate, 2, RoundingMode.HALF_UP).doubleValue();
    }

    /**
     * Kiểm tra số dư ví <= 1 giờ duy trì, gửi email cảnh báo.
     */
    @Transactional
    public void checkAndAlertLowBalance(String userId) {
        UserWallet wallet = walletRepo.findByUserId(userId).orElse(null);
        if (wallet == null || wallet.getBalance().compareTo(BigDecimal.ZERO) <= 0 || !"ACTIVE".equals(wallet.getWalletStatus())) {
            return;
        }

        BigDecimal burnRate = calculateCurrentBurnRate(userId);
        if (burnRate.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }

        double hoursRemaining = calculateHoursRemaining(wallet.getBalance(), burnRate);

        // Trigger alert if remaining hours <= 1.0 hour
        if (hoursRemaining <= 1.0) {
            LocalDateTime now = LocalDateTime.now();
            if (wallet.getLastLowBalanceWarnedAt() != null) {
                long minutesSinceLastWarn = Duration.between(wallet.getLastLowBalanceWarnedAt(), now).toMinutes();
                if (minutesSinceLastWarn < 60) {
                    // Debounced: already warned within the last 60 minutes
                    return;
                }
            }

            wallet.setLastLowBalanceWarnedAt(now);
            walletRepo.save(wallet);

            // Dispatch Warning Email
            userRepo.findById(userId).ifPresent(user -> {
                try {
                    Map<String, String> emailParams = new HashMap<>();
                    emailParams.put("templateName", "vm-low-balance-alert.html");
                    emailParams.put("subject", "⚠️ Cảnh báo số dư ví sắp hết (còn dưới 1 giờ duy trì máy ảo)");
                    emailParams.put("fullName", user.getFullName() != null ? user.getFullName() : user.getEmail());
                    emailParams.put("currentBalance", wallet.getBalance().toPlainString() + " VND");
                    emailParams.put("hoursRemaining", String.format("%.1f", hoursRemaining));
                    emailParams.put("burnRate", burnRate.toPlainString() + " VND/giờ");
                    emailService.sendTemplatedEmail(user.getEmail(), emailParams);
                } catch (Exception e) {
                    log.error("Không thể gửi email cảnh báo số dư thấp cho user {}", user.getEmail(), e);
                }
            });
        }
    }
}
