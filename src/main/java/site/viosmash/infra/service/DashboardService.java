package site.viosmash.infra.service;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;
import site.viosmash.infra.dto.response.StatisticCount;
import site.viosmash.infra.repository.ServerRepository;
import site.viosmash.infra.repository.UserRepository;
import site.viosmash.infra.repository.VirtualMachineRepository;
import site.viosmash.infra.util.enums.Status;

import java.util.List;

@Service
@RequiredArgsConstructor
@FieldDefaults(makeFinal = true, level = AccessLevel.PRIVATE)
public class DashboardService {

    VirtualMachineRepository virtualMachineRepository;

    ServerRepository serverRepository;

    UserRepository userRepository;

    public StatisticCount getStatistic() {
        StatisticCount vmStatistic = virtualMachineRepository.countVm();
        StatisticCount serverStatistic = serverRepository.countServer();

        vmStatistic.setTotalHostRunning(serverStatistic.getTotalHostRunning());
        vmStatistic.setTotalHostStopped(serverStatistic.getTotalHostStopped());
        vmStatistic.setTotalUser(userRepository.countByStatus(Status.ACTIVE.getValue()));
        return vmStatistic;
    }

    public List<StatisticCount> getVmCreatedByMonth(Integer year) {
        return this.virtualMachineRepository.countByYear(year);
    }
}
