package site.viosmash.infra.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Entity
@Accessors(chain = true)
@Table(name = "firewall_apply_rule")
public class FirewallApplyRule extends BaseEntity {

    @Column(name = "firewall_id")
    private String firewallId;

    @Column(name = "vm_id")
    private String vmId;
}