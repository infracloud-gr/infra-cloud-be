package site.viosmash.infra.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Data;

@Data
@Entity
@Table(name = "port_forwarding")
public class PortForwarding extends BaseEntity {

    private String name;

    @Column(name = "vm_id")
    private String vmId;

    @Column(name = "vm_port")
    private int vmPort;

    @Column(name = "server_port")
    private int serverPort;

    @Column(name = "compute_server_id")
    private String computeServerId;

    @Column(name = "router_id")
    private String routerId;

    @Column(name = "router_port_id")
    private String routerPortId;

    @Column(name = "is_http")
    private Boolean isHttp;

    @Column(name = "prefix_domain")
    private String prefixDomain;

    @Column(name = "external_router_id")
    private String externalRouterId;
}