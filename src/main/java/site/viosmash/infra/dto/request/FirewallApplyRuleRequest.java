package site.viosmash.infra.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class FirewallApplyRuleRequest {

    @NotEmpty
    @NotNull
    private String firewallId;

    @NotEmpty
    @NotNull
    private String deviceId;

    @NotNull
    private Integer deviceType;
}