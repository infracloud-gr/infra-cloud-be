package site.viosmash.infra.schedule;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import site.viosmash.infra.entity.HourlyBillingRecord;
import site.viosmash.infra.entity.UserWallet;
import site.viosmash.infra.entity.VirtualMachine;
import site.viosmash.infra.repository.HourlyBillingRecordRepository;
import site.viosmash.infra.repository.UserRepository;
import site.viosmash.infra.repository.UserWalletRepository;
import site.viosmash.infra.repository.VirtualMachineRepository;
import site.viosmash.infra.service.EmailService;
import site.viosmash.infra.service.SseService;
import site.viosmash.infra.service.VirtualMachineService;
import site.viosmash.infra.service.billing.HourlyBillingService;
import site.viosmash.infra.service.billing.MeteringCalculationEngine;
import site.viosmash.infra.service.billing.WalletLedgerService;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class ProductionHourlyBillingScheduler {

    private final UserWalletRepository walletRepo;
    private final UserRepository userRepo;
    private final MeteringCalculationEngine meteringEngine;
    private final WalletLedgerService ledgerService;
    private final HourlyBillingRecordRepository billingRecordRepo;
    private final VirtualMachineRepository vmRepo;
    private final VirtualMachineService vmService;
    private final EmailService emailService;
    private final HourlyBillingService hourlyBillingService;
    private final SseService sseService;

    /**
     * JOB 1: Giám sát số dư duy trì <= 1 giờ (Mỗi 5 phút/lần)
     * Xử lý theo chunk 100 users để không quá tải bộ nhớ RAM
     */
    @Scheduled(cron = "0 */5 * * * ?")
    public void monitorLowBalanceChunked() {
        int page = 0;
        int pageSize = 100;
        Page<UserWallet> walletPage;

        do {
            walletPage = walletRepo.findAllByWalletStatus(PageRequest.of(page, pageSize), "ACTIVE");
            for (UserWallet wallet : walletPage.getContent()) {
                try {
                    hourlyBillingService.checkAndAlertLowBalance(wallet.getUserId());
                } catch (Exception e) {
                    log.error("Lỗi khi quét cảnh báo số dư thấp cho user {}", wallet.getUserId(), e);
                }
            }
            page++;
        } while (walletPage.hasNext());
    }

    /**
     * JOB 2: Quyết toán cước Time-Bucket theo giờ (Vào phút 00 mỗi giờ)
     */
    @Scheduled(cron = "0 0 * * * ?")
    public void executeHourlyTimeBucketBilling() {
        LocalDateTime windowEnd = LocalDateTime.now().withMinute(0).withSecond(0).withNano(0);
        LocalDateTime windowStart = windowEnd.minusHours(1);
        log.info("Bắt đầu quyết toán cước định kỳ khung giờ: {} -> {}", windowStart, windowEnd);

        int page = 0;
        int pageSize = 100;
        Page<UserWallet> walletPage;

        do {
            walletPage = walletRepo.findAll(PageRequest.of(page, pageSize));
            for (UserWallet wallet : walletPage.getContent()) {
                processSingleUserHourlyBilling(wallet, windowStart, windowEnd);
            }
            page++;
        } while (walletPage.hasNext());
    }

    private void processSingleUserHourlyBilling(UserWallet wallet, LocalDateTime start, LocalDateTime end) {
        String userId = wallet.getUserId();
        try {
            // Idempotency: skip if already billed for this hour
            if (billingRecordRepo.existsByUserIdAndBillingHour(userId, end)) {
                log.info("User {} đã được quyết toán cước cho khung giờ {}. Bỏ qua.", userId, end);
                return;
            }

            MeteringCalculationEngine.MeteringResult result = meteringEngine.calculateWindowUsage(userId, start, end);
            if (result.getTotalCost().compareTo(BigDecimal.ZERO) <= 0) {
                return;
            }

            // 1. Deduct funds with optimistic locking retry
            String refId = "HBR_" + userId + "_" + end.toString();
            String formattedNote = String.format("Cước Compute: %,d đ, Storage: %,d đ (Khung giờ %02d:00 - %02d:00 %02d/%02d/%d)",
                    result.computeCost().longValue(),
                    result.storageCost().longValue(),
                    start.getHour(),
                    end.getHour(),
                    end.getDayOfMonth(),
                    end.getMonthValue(),
                    end.getYear()
            );
            UserWallet updatedWallet = ledgerService.deductFundsWithRetry(
                    userId,
                    result.getTotalCost(),
                    refId,
                    formattedNote
            );

            // 2. Persist HourlyBillingRecord
            HourlyBillingRecord record = new HourlyBillingRecord()
                    .setUserId(userId)
                    .setBillingHour(end)
                    .setComputeAmount(result.computeCost())
                    .setStorageAmount(result.storageCost())
                    .setTotalAmount(result.getTotalCost())
                    .setRunningVmSeconds(result.activeSeconds())
                    .setTotalStorageGb(result.totalStorageGb())
                    .setBillingStatus(updatedWallet.getBalance().compareTo(BigDecimal.ZERO) >= 0 ? "SUCCESS" : "INSUFFICIENT_FUNDS");
            billingRecordRepo.save(record);

            // 3. Auto-shutdown when wallet balance is depleted
            if (updatedWallet.getBalance().compareTo(BigDecimal.ZERO) <= 0) {
                handleWalletDepletion(updatedWallet);
            }

        } catch (Exception e) {
            log.error("Lỗi khi quyết toán cước định kỳ cho user {}", userId, e);
        }
    }

    private void handleWalletDepletion(UserWallet wallet) {
        String userId = wallet.getUserId();
        log.warn("Ví user {} đã cạn số dư ({} VND). Tiến hành khóa tài khoản và ngắt máy ảo...", userId, wallet.getBalance());

        wallet.setWalletStatus("SUSPENDED");
        walletRepo.save(wallet);

        // Turn off all running VMs to prevent further debt
        List<VirtualMachine> runningVms = vmRepo.findAllByCreatedUserAndStatus(userId, 1);
        for (VirtualMachine vm : runningVms) {
            try {
                vmService.turnOff(vm.getId());
                log.info("Đã ngắt máy ảo {} để bảo vệ nợ cước cho user {}", vm.getId(), userId);
            } catch (Exception e) {
                log.error("Không thể ngắt VM {} do sự cố hạ tầng!", vm.getId(), e);
            }
        }

        // Notify client via realtime SSE
        Map<String, Object> suspendEvent = new HashMap<>();
        suspendEvent.put("type", "WALLET_SUSPENDED");
        suspendEvent.put("userId", userId);
        suspendEvent.put("balance", wallet.getBalance());
        suspendEvent.put("message", "Số dư ví đã cạn. Toàn bộ máy ảo đã được tạm dừng để bảo vệ tài khoản.");
        sseService.sendEvent("billing:" + userId, suspendEvent);

        // Notify client via Email
        userRepo.findById(userId).ifPresent(user -> {
            try {
                Map<String, String> emailParams = new HashMap<>();
                emailParams.put("templateName", "vm-suspended-out-of-balance.html");
                emailParams.put("subject", "⛔ Toàn bộ máy ảo của bạn đã tạm dừng do cạn số dư ví");
                emailParams.put("fullName", user.getFullName() != null ? user.getFullName() : user.getEmail());
                emailParams.put("currentBalance", wallet.getBalance().toPlainString() + " VND");
                emailService.sendTemplatedEmail(user.getEmail(), emailParams);
            } catch (Exception e) {
                log.error("Không thể gửi email thông báo ngừng dịch vụ cho user {}", user.getEmail(), e);
            }
        });
    }
}
