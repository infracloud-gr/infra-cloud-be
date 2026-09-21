package site.viosmash.infra.schedule;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import site.viosmash.infra.entity.UserWallet;
import site.viosmash.infra.entity.VirtualMachine;
import site.viosmash.infra.repository.UserRepository;
import site.viosmash.infra.repository.UserWalletRepository;
import site.viosmash.infra.repository.VirtualMachineRepository;
import site.viosmash.infra.service.EmailService;
import site.viosmash.infra.service.VirtualMachineService;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class ResourceReclamationScheduler {

    private final UserWalletRepository walletRepo;
    private final UserRepository userRepo;
    private final VirtualMachineRepository vmRepo;
    private final VirtualMachineService vmService;
    private final EmailService emailService;

    /**
     * D-Day Data Reclamation Policy: Runs daily at 03:00 AM
     * Reclaims Ceph disks and deletes VMs for accounts suspended > 30 days
     */
    @Scheduled(cron = "0 0 3 * * ?")
    public void enforceDataReclamationPolicy() {
        LocalDateTime thirtyDaysAgo = LocalDateTime.now().minusDays(30);

        List<UserWallet> abandonedWallets = walletRepo.findAbandonedWallets("SUSPENDED", thirtyDaysAgo);
        log.info("D-Day Reclamation Scan: Tìm thấy {} ví bị SUSPENDED quá 30 ngày cần thu hồi.", abandonedWallets.size());

        for (UserWallet wallet : abandonedWallets) {
            String userId = wallet.getUserId();
            log.warn("TIẾN HÀNH THU HỒI TÀI NGUYÊN CỦA USER {} (Quá hạn 30 ngày kể từ lần cập nhật cuối)", userId);

            List<VirtualMachine> vms = vmRepo.findAllByCreatedUserAndStatusNot(userId, -1);
            for (VirtualMachine vm : vms) {
                try {
                    vmService.delete(vm.getId());
                    log.info("Đã xóa vĩnh viễn VM {} và giải phóng đĩa Ceph cho user {}", vm.getId(), userId);
                } catch (Exception e) {
                    log.error("Lỗi khi thu hồi VM {} của user {}", vm.getId(), userId, e);
                }
            }

            wallet.setWalletStatus("TERMINATED");
            walletRepo.save(wallet);

            userRepo.findById(userId).ifPresent(user -> {
                try {
                    Map<String, String> emailParams = new HashMap<>();
                    emailParams.put("templateName", "resource-terminated.html");
                    emailParams.put("subject", "Thông báo thanh lý tài nguyên đám mây do quá hạn 30 ngày");
                    emailParams.put("fullName", user.getFullName() != null ? user.getFullName() : user.getEmail());
                    emailService.sendTemplatedEmail(user.getEmail(), emailParams);
                } catch (Exception e) {
                    log.error("Không thể gửi email thanh lý tài nguyên cho user {}", user.getEmail(), e);
                }
            });
        }
    }
}
