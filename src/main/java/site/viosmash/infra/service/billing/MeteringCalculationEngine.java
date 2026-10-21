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
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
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
    public MeteringResult calculateWindowUsage(String userId, LocalDateTime windowStart, LocalDateTime windowEnd, Integer billingType) {

        // ── COMPUTE: Flat-rate pricing from flavor (snapshot into VmUsageSession) ──────────────
        List<VmUsageSession> sessions = sessionRepo.findOverlappingSessions(userId, windowStart, windowEnd);
        BigDecimal totalComputeCost = BigDecimal.ZERO;
        long totalActiveSeconds = 0;
        int vmCount = 0;

        for (VmUsageSession session : sessions) {
            if (session.getIsFinal()) {
                session.setIsLastCharge(Boolean.TRUE);
            }
            LocalDateTime effectiveStart = session.getStartedAt().isAfter(windowStart)
                    ? session.getStartedAt() : windowStart;
            LocalDateTime effectiveStop = (session.getStoppedAt() != null
                    && session.getStoppedAt().isBefore(windowEnd))
                    ? session.getStoppedAt() : windowEnd;

            if (!effectiveStop.isAfter(effectiveStart)) {
                continue;
            }

            // Skip sessions that do not match the expected billing type
            if (billingType != null && session.getBillingType() != null && !session.getBillingType().equals(billingType)) {
                continue;
            }

            long activeSeconds = Duration.between(effectiveStart, effectiveStop).getSeconds();
            totalActiveSeconds += activeSeconds;
            vmCount++;

            // Tính toán tỷ lệ thời gian active so với tổng thời gian của chu kỳ
            long totalWindowSeconds = Duration.between(windowStart, windowEnd).getSeconds();
            if (totalWindowSeconds <= 0) totalWindowSeconds = 1;

            BigDecimal activeRatio = BigDecimal.valueOf(activeSeconds)
                    .divide(BigDecimal.valueOf(totalWindowSeconds), 8, RoundingMode.HALF_UP);
            BigDecimal sessionCost = session.getPrice().multiply(activeRatio);
            totalComputeCost = totalComputeCost.add(sessionCost);

            log.debug("VM session {}: {}s / {}s × {} = {} VND (VM: {})",
                    session.getId(), activeSeconds, totalWindowSeconds, session.getPrice(),
                    sessionCost.setScale(4, RoundingMode.HALF_UP), session.getVmId());
        }

        // ── STORAGE: Storage from extra Volumes (Root disk is included in flavor price) ─────────
        PricingHistory pricing = pricingRepo.findCurrentPricing(windowStart).orElseGet(() ->
            new PricingHistory()
                .setVcpuPriceHour(new BigDecimal("150.0000"))
                .setRamGbPriceHour(new BigDecimal("100.0000"))
                .setStorageGbPriceHour(new BigDecimal("2.0000"))
        );

        Long volumeDiskGb = volumeRepo.sumSizeGbByUser(userId);
        long totalDiskGb = (volumeDiskGb != null ? volumeDiskGb : 0L);

        // Tính tỷ lệ thời gian window ra đơn vị giờ
//        BigDecimal windowHours = BigDecimal.valueOf(totalWindowSeconds)
//                .divide(new BigDecimal("3600"), 8, RoundingMode.HALF_UP);

        BigDecimal totalStorageCost = pricing.getStorageGbPriceHour()
                .multiply(BigDecimal.valueOf(totalDiskGb));

        sessionRepo.saveAll(sessions);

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
