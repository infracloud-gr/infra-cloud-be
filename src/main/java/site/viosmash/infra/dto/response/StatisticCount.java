package site.viosmash.infra.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AccessLevel;
import lombok.Data;
import lombok.experimental.FieldDefaults;

@Data
@FieldDefaults(level = AccessLevel.PRIVATE)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class StatisticCount {

    Number totalVm;

    Number totalVmRunning;

    Number totalVmStopped;

    Number totalVmError;

    Number totalUser;

    Number totalHostRunning;

    Number totalHostStopped;

    Number month;

    public StatisticCount(Number totalVm, Number totalVmRunning, Number totalVmStopped, Number totalVmError) {
        this.totalVm = totalVm;
        this.totalVmRunning = totalVmRunning;
        this.totalVmStopped = totalVmStopped;
        this.totalVmError = totalVmError;
    }

    public StatisticCount(Number totalHostRunning, Number totalHostStopped) {
        this.totalHostRunning = totalHostRunning;
        this.totalHostStopped = totalHostStopped;
    }

    public StatisticCount(Number month, Number totalVm, Number x) {
        this.totalVm = totalVm;
        this.month = month;
    }
}
