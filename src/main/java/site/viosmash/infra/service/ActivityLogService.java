package site.viosmash.infra.service;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import site.viosmash.infra.dto.response.ActivityLogResponse;
import site.viosmash.infra.entity.User;
import site.viosmash.infra.repository.ActivityLogRepository;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.RoleType;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Service
@RequiredArgsConstructor
@FieldDefaults(makeFinal = true, level = AccessLevel.PRIVATE)
public class ActivityLogService {

    ActivityLogRepository activityLogRepository;

    Util util;

    public Page<ActivityLogResponse> getList(
            Pageable pageable,
            String keyword,
            Integer action,
            Integer module,
            Integer status,
            LocalDate startDate,
            LocalDate endDate
    ) {
        if (keyword == null) {
            keyword = "%%";
        } else {
            keyword = "%" + keyword.toLowerCase() + "%";
        }

        LocalDateTime start = null;
        LocalDateTime end = null;
        if (startDate != null) start = startDate.atStartOfDay();
        if (endDate != null) end = endDate.atTime(LocalTime.MAX);

        User user = util.getUser();
        String userId = user.getId();
        if (user.getRoleType() == RoleType.ADMIN.getValue()) {
            userId = null;
        }

        return activityLogRepository.findAllByKeyword(pageable, userId, keyword, action, module, status, start, end);
    }
}
