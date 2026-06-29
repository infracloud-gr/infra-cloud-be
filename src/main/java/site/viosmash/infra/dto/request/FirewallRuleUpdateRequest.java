package site.viosmash.infra.dto.request;

import lombok.Data;

@Data
public class FirewallRuleUpdateRequest {

    private Integer protocol;

    private Integer type;

    private String portRange;

    private String sourceIp;

    private String destinationIp;

    private Integer priority;

    private String description;

    private String action;
}