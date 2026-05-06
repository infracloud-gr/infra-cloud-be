package site.viosmash.infra.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.experimental.Accessors;


@Data
@Entity
@Table(name = "firewall_rule")
@Accessors(chain = true)
public class FirewallRule extends BaseEntity {

    @Column(nullable = false, name = "firewall_id")
    private String firewallId;

    private Integer protocol;

    private Integer type;

    @Column(name = "port_range")
    private String portRange;

    @Column(name = "source_ip")
    private String sourceIp;

    @Column(name = "destination_ip")
    private String destinationIp;

    private Integer priority;

    private String description;

    private String action;
}