package site.viosmash.infra.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class FirewallRuleResponse {

    private String id;

    private String firewallId;

    private Integer protocol;

    private Integer type;

    private String portRange;

    private String sourceIp;

    private String destinationIp;

    private Integer priority;

    private String description;

    private String action;
}