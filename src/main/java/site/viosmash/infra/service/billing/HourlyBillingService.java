package site.viosmash.infra.service.billing;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.viosmash.infra.entity.PricingHistory;
import site.viosmash.infra.entity.User;
import site.viosmash.infra.entity.UserWallet;
import site.viosmash.infra.entity.VirtualMachine;
import site.viosmash.infra.repository.PricingHistoryRepository;
import site.viosmash.infra.repository.UserRepository;
import site.viosmash.infra.repository.UserWalletRepository;
import site.viosmash.infra.repository.VirtualMachineRepository;
import site.viosmash.infra.repository.VolumeRepository;
import site.viosmash.infra.service.EmailService;
import site.viosmash.infra.service.SseService;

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
public class HourlyBillingService {

    private final UserWalletRepository walletRepo;
    private final UserRepository userRepo;
    private final VirtualMachineRepository vmRepo;
    private final VolumeRepository volumeRepo;
    private final PricingHistoryRepository pricingRepo;
    private final SseService sseService;
    private final EmailService emailService;

    /**
     * Calculate current hourly burn rate (Compute for RUNNING VMs + Storage 24/7)
     */
    public BigDecimal calculateCurrentBurnRate(String userId) {
        PricingHistory pricing = pricingRepo.findCurrentPricing(LocalDateTime.now()).orElseGet(() ->
            new PricingHistory()
                .setVcpuPriceHour(new BigDecimal("150.0000"))
                .setRamGbPriceHour(new BigDecimal("100.0000"))
                .setStorageGbPriceHour(new BigDecimal("2.0000"))
        );

        // Compute burn rate only for ACTIVE/RUNNING VMs (status == 1)
        List<VirtualMachine> runningVms = vmRepo.findAllByCreatedUserAndStatus(userId, 1);
        BigDecimal computeRatePerHour = BigDecimal.ZERO;
        for (VirtualMachine vm : runningVms) {
            BigDecimal vcpuCost = pricing.getVcpuPriceHour().multiply(BigDecimal.valueOf(vm.getVcpu() != null ? vm.getVcpu() : 0));
            BigDecimal ramCost = pricing.getRamGbPriceHour().multiply(BigDecimal.valueOf(vm.getRam() != null ? vm.getRam() : 0));
            computeRatePerHour = computeRatePerHour.add(vcpuCost).add(ramCost);
        }

        // Storage burn rate for all non-deleted VMs (status != -1) and volumes
        List<VirtualMachine> allVms = vmRepo.findAllByCreatedUserAndStatusNot(userId, -1);
        long rootDiskGb = allVms.stream()
                .filter(vm -> vm.getRootDisk() != null)
                .mapToLong(VirtualMachine::getRootDisk)
                .sum();
        Long volumeDiskGb = volumeRepo.sumSizeGbByUser(userId);
        long totalDiskGb = rootDiskGb + (volumeDiskGb != null ? volumeDiskGb : 0L);

        BigDecimal storageRatePerHour = pricing.getStorageGbPriceHour().multiply(BigDecimal.valueOf(totalDiskGb));

        return computeRatePerHour.add(storageRatePerHour).setScale(4, RoundingMode.HALF_UP);
    }

    /**
     * Calculate remaining hours based on wallet balance and current burn rate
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
     * Check if user's balance can sustain <= 1 hour of runtime, and trigger SSE + Email alerts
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

            log.warn("User {} có số dư ví chỉ còn duy trì được {} giờ (Burn Rate: {} đ/h, Balance: {} đ)",
                    userId, String.format("%.1f", hoursRemaining), burnRate, wallet.getBalance());

            // 1. Dispatch Realtime SSE Event
            Map<String, Object> alertPayload = new HashMap<>();
            alertPayload.put("type", "LOW_BALANCE_WARNING");
            alertPayload.put("userId", userId);
            alertPayload.put("balance", wallet.getBalance());
            alertPayload.put("burnRate", burnRate);
            alertPayload.put("hoursRemaining", hoursRemaining);
            alertPayload.put("message", String.format("Cảnh báo: Số dư ví của bạn chỉ còn đủ duy trì dịch vụ trong khoảng %.1f giờ! Vui lòng nạp thêm tiền để tránh gián đoạn.", hoursRemaining));
            sseService.sendEvent("billing:" + userId, alertPayload);

            // 2. Dispatch Warning Email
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
