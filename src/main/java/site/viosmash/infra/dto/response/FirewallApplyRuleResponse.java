package site.viosmash.infra.dto.response;

import lombok.Data;
import site.viosmash.infra.entity.FirewallRule;

import java.util.List;

@Data
public class FirewallApplyRuleResponse {

    private String firewallId;

    private String firewallName;

    private String deviceId;

    private Integer deviceType;

    private List<FirewallRule> firewallRules;

    public FirewallApplyRuleResponse(String firewallId, String firewallName, String deviceId, Integer deviceType) {
        this.firewallId = firewallId;
        this.firewallName = firewallName;
        this.deviceId = deviceId;
        this.deviceType = deviceType;
    }
}