package site.viosmash.infra.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class FirewallRuleCreateRequest {

    @NotEmpty(message = "firewallId is required")
    private String firewallId;

    @NotNull(message = "protocol is required")
    private Integer protocol;

    @NotNull(message = "type is required")
    private Integer type;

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