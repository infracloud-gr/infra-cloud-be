package site.viosmash.infra.service;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;
import site.viosmash.infra.dto.response.ActivityHeatmapResponse;
import site.viosmash.infra.dto.response.ResourceAllocationResponse;
import site.viosmash.infra.dto.response.TicketStatisticsResponse;
import site.viosmash.infra.dto.response.UsageTrendsResponse;
import site.viosmash.infra.repository.ActivityLogRepository;
import site.viosmash.infra.repository.ServerRepository;
import site.viosmash.infra.repository.TicketRepository;
import site.viosmash.infra.repository.VirtualMachineRepository;
import site.viosmash.infra.util.enums.OperatingSystemType;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@FieldDefaults(makeFinal = true, level = AccessLevel.PRIVATE)
public class ReportService {

    ServerRepository serverRepository;

    VirtualMachineRepository virtualMachineRepository;

    TicketRepository ticketRepository;

    ActivityLogRepository activityLogRepository;

    public ResourceAllocationResponse getResourceAllocation() {
        List<Object[]> serverRes = serverRepository.sumTotalResources();
        List<Object[]> vmRes = virtualMachineRepository.sumAllocatedResources();

        Long totalCpu = 0L;
        Double totalRam = 0.0;
        if (!serverRes.isEmpty() && serverRes.get(0) != null) {
            Object[] row = serverRes.get(0);
            totalCpu = row[0] != null ? ((Number) row[0]).longValue() : 0L;
            totalRam = row[1] != null ? ((Number) row[1]).doubleValue() : 0.0;
        }

        Long allocatedCpu = 0L;
        Double allocatedRam = 0.0;
        if (!vmRes.isEmpty() && vmRes.get(0) != null) {
            Object[] row = vmRes.get(0);
            allocatedCpu = row[0] != null ? ((Number) row[0]).longValue() : 0L;
            allocatedRam = row[1] != null ? ((Number) row[1]).doubleValue() : 0.0;
        }

        return ResourceAllocationResponse.builder()
                .totalCpu(totalCpu)
                .allocatedCpu(allocatedCpu)
                .totalRam(totalRam)
                .allocatedRam(allocatedRam)
                .build();
    }

    public TicketStatisticsResponse getTicketStatistics() {
        List<Object[]> statusCounts = ticketRepository.countTicketsByStatus();
        Double avgResolutionTime = ticketRepository.getAverageClosedResolutionTime();
        if (avgResolutionTime == null) {
            avgResolutionTime = 0.0;
        }

        Map<String, Long> distribution = new HashMap<>();
        distribution.put("OPEN", 0L);
        distribution.put("IN_PROGRESS", 0L);
        distribution.put("RESOLVED", 0L);
        distribution.put("CLOSED", 0L);

        long totalTickets = 0L;
        long resolvedCount = 0L;
        long closedCount = 0L;

        for (Object[] row : statusCounts) {
            if (row == null || row[0] == null) continue;
            Integer statusVal = ((Number) row[0]).intValue();
            Long count = row[1] != null ? ((Number) row[1]).longValue() : 0L;
            totalTickets += count;

            switch (statusVal) {
                case 0 -> distribution.put("OPEN", count);
                case 1 -> distribution.put("IN_PROGRESS", count); // PENDING in DB is mapped to IN_PROGRESS
                case 2 -> {
                    distribution.put("RESOLVED", count);
                    resolvedCount += count;
                }
                case 3 -> {
                    distribution.put("CLOSED", count);
                    closedCount += count;
                }
            }
        }

        double resolutionRate = totalTickets > 0 ? (double) (resolvedCount + closedCount) / totalTickets : 0.0;

        return TicketStatisticsResponse.builder()
                .totalTickets(totalTickets)
                .avgResolutionTime(avgResolutionTime)
                .resolutionRate(resolutionRate)
                .statusDistribution(distribution)
                .build();
    }

    public UsageTrendsResponse getUsageTrends() {
        // OS trends
        List<Object[]> osDb = virtualMachineRepository.findTopOSUsage();
        List<UsageTrendsResponse.PopularItem> topOS = osDb.stream().map(row -> {
            Integer osVal = ((Number) row[0]).intValue();
            Long count = row[1] != null ? ((Number) row[1]).longValue() : 0L;
            String osName = "UNKNOWN";
            try {
                osName = OperatingSystemType.of(osVal).name();
            } catch (Exception ignored) {}
            return UsageTrendsResponse.PopularItem.builder()
                    .name(osName)
                    .count(count)
                    .build();
        }).collect(Collectors.toList());

        // Flavor trends
        List<Object[]> flavorDb = virtualMachineRepository.findTopFlavorUsage();
        List<UsageTrendsResponse.PopularItem> topFlavors = flavorDb.stream().map(row -> {
            String name = row[0] != null ? (String) row[0] : "UNKNOWN";
            Long count = row[1] != null ? ((Number) row[1]).longValue() : 0L;
            return UsageTrendsResponse.PopularItem.builder()
                    .name(name)
                    .count(count)
                    .build();
        }).collect(Collectors.toList());

        return UsageTrendsResponse.builder()
                .topOS(topOS)
                .topFlavors(topFlavors)
                .build();
    }

    public List<ActivityHeatmapResponse> getActivityHeatmap(String monthStr) {
        YearMonth ym;
        try {
            ym = YearMonth.parse(monthStr);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Tháng không đúng định dạng YYYY-MM. Ví dụ: 2026-08");
        }

        LocalDateTime start = ym.atDay(1).atStartOfDay();
        LocalDateTime end = ym.atEndOfMonth().atTime(LocalTime.MAX);

        List<Object[]> dbData = activityLogRepository.countDailyActionsInMonth(start, end);

        // Date -> Action(1, 2, 3) -> Count
        Map<String, Map<Integer, Long>> dateActionMap = new HashMap<>();

        for (Object[] row : dbData) {
            if (row == null || row[0] == null) continue;
            String date = (String) row[0];
            Integer action = row[1] != null ? ((Number) row[1]).intValue() : 0;
            Long count = row[2] != null ? ((Number) row[2]).longValue() : 0L;

            dateActionMap.computeIfAbsent(date, k -> new HashMap<>()).put(action, count);
        }

        List<ActivityHeatmapResponse> heatmap = new ArrayList<>();
        LocalDate current = ym.atDay(1);
        LocalDate endLocalDate = ym.atEndOfMonth();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd");

        while (!current.isAfter(endLocalDate)) {
            String dateKey = current.format(formatter);
            Map<Integer, Long> actions = dateActionMap.getOrDefault(dateKey, Collections.emptyMap());

            heatmap.add(ActivityHeatmapResponse.builder()
                    .date(dateKey)
                    .createCount(actions.getOrDefault(1, 0L))
                    .updateCount(actions.getOrDefault(2, 0L))
                    .deleteCount(actions.getOrDefault(3, 0L))
                    .build());

            current = current.plusDays(1);
        }

        return heatmap;
    }
}
