package site.viosmash.infra.dto.response;

import lombok.Data;
import site.viosmash.infra.entity.FirewallRule;

import java.util.List;

@Data
public class FirewallApplyRuleResponse {

    private String id;

    private String name;

    private String vmId;

    private List<FirewallRule> firewallRules;

    public FirewallApplyRuleResponse(String firewallId, String firewallName, String vmId) {
        this.id = firewallId;
        this.name = firewallName;
        this.vmId = vmId;
    }
}