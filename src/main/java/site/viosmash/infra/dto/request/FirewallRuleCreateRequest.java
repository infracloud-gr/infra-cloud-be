package site.viosmash.infra.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class FirewallRuleCreateRequest {

    @NotEmpty(message = "firewallId is required")
    private String firewallId;

    @NotNull(message = "protocol is required")
    private Integer protocol;

    @NotEmpty(message = "portRange is required")
    private String portRange;

    private String sourceIp;

    private String destinationIp;

    @NotNull(message = "priority is required")
    private Integer priority;

    private String description;

    @NotEmpty(message = "action is required")
    private String action;
}