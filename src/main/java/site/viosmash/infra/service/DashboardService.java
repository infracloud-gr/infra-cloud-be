package site.viosmash.infra.service;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;
import site.viosmash.infra.dto.response.StatisticCount;
import site.viosmash.infra.entity.User;
import site.viosmash.infra.repository.ServerRepository;
import site.viosmash.infra.repository.UserRepository;
import site.viosmash.infra.repository.VirtualMachineRepository;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.RoleType;
import site.viosmash.infra.util.enums.Status;

import java.util.List;

@Service
@RequiredArgsConstructor
@FieldDefaults(makeFinal = true, level = AccessLevel.PRIVATE)
public class DashboardService {

    VirtualMachineRepository virtualMachineRepository;

    ServerRepository serverRepository;

    UserRepository userRepository;

    Util util;

    public StatisticCount getStatistic() {
        String userId = null;
        User user = util.getUser();
        if (user.getRoleType().equals(RoleType.USER.getValue())) {
            userId = user.getId();
        }

        StatisticCount vmStatistic = virtualMachineRepository.countVm(userId);
        StatisticCount serverStatistic = serverRepository.countServer();

        vmStatistic.setTotalHostRunning(serverStatistic.getTotalHostRunning());
        vmStatistic.setTotalHostStopped(serverStatistic.getTotalHostStopped());
        vmStatistic.setTotalUser(userRepository.countByStatus(Status.ACTIVE.getValue(), userId));
        return vmStatistic;
    }

    public List<StatisticCount> getVmCreatedByMonth(Integer year) {
        String userId = null;
        User user = util.getUser();
        if (user.getRoleType().equals(RoleType.USER.getValue())) {
            userId = user.getId();
        }

        return this.virtualMachineRepository.countByYear(year, userId);
    }
}
