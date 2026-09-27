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

    /**
     * Tính cước cho một khung giờ (windowStart → windowEnd).
     *
     * <p><b>Compute (per-VM flat-rate):</b>
     * <pre>
     *   cost_vm = pricePerHour_snapshot × (activeSeconds / 3600)
     * </pre>
     * Dùng {@code pricePerHour} đã được snapshot vào {@link VmUsageSession}
     * tại thời điểm VM bật — không phụ thuộc PricingHistory.
     * Precision: per-second (charge theo giờ, tính theo giây).
     *
     * <p><b>Storage (24/7 flat-rate):</b>
     * Vẫn dùng {@code storageGbPriceHour} từ PricingHistory.
     */
    public MeteringResult calculateWindowUsage(String userId, LocalDateTime windowStart, LocalDateTime windowEnd) {

        // ── COMPUTE: Per-VM hourly pricing (per-second precision) ──────────────
        List<VmUsageSession> sessions = sessionRepo.findOverlappingSessions(userId, windowStart, windowEnd);
        BigDecimal totalComputeCost = BigDecimal.ZERO;
        long totalActiveSeconds = 0;
        int vmCount = 0;

        for (VmUsageSession session : sessions) {
            LocalDateTime effectiveStart = session.getStartedAt().isAfter(windowStart)
                    ? session.getStartedAt() : windowStart;
            LocalDateTime effectiveStop = (session.getStoppedAt() != null
                    && session.getStoppedAt().isBefore(windowEnd))
                    ? session.getStoppedAt() : windowEnd;

            if (!effectiveStop.isAfter(effectiveStart)) {
                continue;
            }

            long activeSeconds = Duration.between(effectiveStart, effectiveStop).getSeconds();
            totalActiveSeconds += activeSeconds;
            vmCount++;

            // cost = pricePerHour × (activeSeconds / 3600)
            // Tính theo giây để chính xác (BigDecimal 8 chữ số thập phân trung gian)
            BigDecimal pricePerSec = session.getPricePerHour()
                    .divide(new BigDecimal("3600"), 8, RoundingMode.HALF_UP);
            BigDecimal sessionCost = pricePerSec.multiply(BigDecimal.valueOf(activeSeconds));
            totalComputeCost = totalComputeCost.add(sessionCost);

            log.debug("VM session {}: {}s × {}/h = {} VND (VM: {})",
                    session.getId(), activeSeconds, session.getPricePerHour(),
                    sessionCost.setScale(4, RoundingMode.HALF_UP), session.getVmId());
        }

        // ── STORAGE: 24/7 per-GB pricing từ PricingHistory ─────────────────────
        PricingHistory pricing = pricingRepo.findCurrentPricing(windowStart).orElseGet(() ->
            new PricingHistory()
                .setVcpuPriceHour(new BigDecimal("150.0000"))
                .setRamGbPriceHour(new BigDecimal("100.0000"))
                .setStorageGbPriceHour(new BigDecimal("2.0000"))
        );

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
                totalDiskGb,
                vmCount
        );
    }

    public record MeteringResult(
            BigDecimal computeCost,
            BigDecimal storageCost,
            long activeSeconds,
            long totalStorageGb,
            int vmCount
    ) {
        public BigDecimal getTotalCost() {
            return computeCost.add(storageCost);
        }
    }
}
