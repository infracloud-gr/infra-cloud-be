package site.viosmash.infra.service.billing;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import site.viosmash.infra.entity.PricingHistory;
import site.viosmash.infra.entity.VirtualMachine;
import site.viosmash.infra.entity.VmUsageSession;
import site.viosmash.infra.repository.PricingHistoryRepository;
import site.viosmash.infra.repository.VirtualMachineRepository;
import site.viosmash.infra.repository.VmUsageSessionRepository;
import site.viosmash.infra.repository.VolumeRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
@FieldDefaults(level = AccessLevel.PRIVATE)
public class MeteringCalculationEngine {

    VmUsageSessionRepository sessionRepo;
    
    VolumeRepository volumeRepo;
    
    VirtualMachineRepository vmRepo;
    
    PricingHistoryRepository pricingRepo;

    public MeteringResult calculateWindowUsage(String userId, LocalDateTime windowStart, LocalDateTime windowEnd) {
        PricingHistory pricing = pricingRepo.findCurrentPricing(windowStart).orElseGet(() ->
            new PricingHistory()
                .setVcpuPriceHour(new BigDecimal("150.0000"))
                .setRamGbPriceHour(new BigDecimal("100.0000"))
                .setStorageGbPriceHour(new BigDecimal("2.0000"))
        );

        // 1. COMPUTE USAGE (Per-second exact calculation for running VMs in the window)
        List<VmUsageSession> sessions = sessionRepo.findOverlappingSessions(userId, windowStart, windowEnd);
        BigDecimal totalComputeCost = BigDecimal.ZERO;
        long totalActiveSeconds = 0;

        for (VmUsageSession session : sessions) {
            LocalDateTime effectiveStart = session.getStartedAt().isAfter(windowStart) ? session.getStartedAt() : windowStart;
            LocalDateTime effectiveStop = (session.getStoppedAt() != null && session.getStoppedAt().isBefore(windowEnd))
                    ? session.getStoppedAt() : windowEnd;

            if (effectiveStop.isAfter(effectiveStart)) {
                long activeSeconds = Duration.between(effectiveStart, effectiveStop).getSeconds();
                totalActiveSeconds += activeSeconds;

                BigDecimal vcpuCostPerSec = pricing.getVcpuPriceHour().divide(new BigDecimal("3600"), 8, RoundingMode.HALF_UP);
                BigDecimal ramCostPerSec = pricing.getRamGbPriceHour().divide(new BigDecimal("3600"), 8, RoundingMode.HALF_UP);

                BigDecimal sessionCost = vcpuCostPerSec.multiply(BigDecimal.valueOf(session.getVcpu()))
                        .add(ramCostPerSec.multiply(BigDecimal.valueOf(session.getRamGb())))
                        .multiply(BigDecimal.valueOf(activeSeconds));

                totalComputeCost = totalComputeCost.add(sessionCost);
            }
        }

        // 2. STORAGE USAGE (24/7 calculation for non-deleted root disks and detached volumes)
        List<VirtualMachine> vms = vmRepo.findAllByCreatedUserAndStatusNot(userId, -1);
        long rootDiskGb = vms.stream()
                .filter(vm -> vm.getRootDisk() != null)
                .mapToLong(VirtualMachine::getRootDisk)
                .sum();
        Long volumeDiskGb = volumeRepo.sumSizeGbByUser(userId);
        long totalDiskGb = rootDiskGb + (volumeDiskGb != null ? volumeDiskGb : 0L);

        long windowHours = Duration.between(windowStart, windowEnd).toHours();
        if (windowHours <= 0) {
            windowHours = 1;
        }

        BigDecimal totalStorageCost = pricing.getStorageGbPriceHour()
                .multiply(BigDecimal.valueOf(totalDiskGb))
                .multiply(BigDecimal.valueOf(windowHours));

        return new MeteringResult(
                totalComputeCost.setScale(4, RoundingMode.HALF_UP),
                totalStorageCost.setScale(4, RoundingMode.HALF_UP),
                totalActiveSeconds,
                totalDiskGb
        );
    }

    public record MeteringResult(
            BigDecimal computeCost,
            BigDecimal storageCost,
            long activeSeconds,
            long totalStorageGb
    ) {
        public BigDecimal getTotalCost() {
            return computeCost.add(storageCost);
        }
    }
}
