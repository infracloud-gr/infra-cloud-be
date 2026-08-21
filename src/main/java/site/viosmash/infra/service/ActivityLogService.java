package site.viosmash.infra.service;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import site.viosmash.infra.dto.response.ActivityLogResponse;
import site.viosmash.infra.repository.ActivityLogRepository;

@Service
@RequiredArgsConstructor
@FieldDefaults(makeFinal = true, level = AccessLevel.PRIVATE)
public class ActivityLogService {

    ActivityLogRepository activityLogRepository;
    site.viosmash.infra.util.Util util;

    public Page<ActivityLogResponse> getList(
        Pageable pageable, 
        String keyword, 
        Integer action, 
        Integer module, 
        Integer status,
        java.time.LocalDateTime startDate,
        java.time.LocalDateTime endDate
    ) {
        if (keyword == null) {
            keyword = "%%";
        } else {
            keyword = "%" + keyword.toLowerCase() + "%";
        }

        return activityLogRepository.findAllByKeyword(pageable, null, keyword, action, module, status, startDate, endDate);
    }

    public Page<ActivityLogResponse> getMyActivityLogs(
        Pageable pageable,
        Integer action,
        Integer module,
        Integer status
    ) {
        String userId = util.getUser().getId();
        return activityLogRepository.findAllByKeyword(pageable, userId, "%%", action, module, status, null, null);
    }
}
