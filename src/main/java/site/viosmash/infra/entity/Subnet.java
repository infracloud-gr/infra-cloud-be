package site.viosmash.infra.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.experimental.Accessors;

import java.util.Arrays;
import java.util.List;

@Entity
@Table(name = "subnet")
@Data
@Accessors(chain = true)
public class Subnet extends BaseEntity {

    private String name;

    @Column(name = "vlan_id")
    private Integer vlanId;

    @Column(name = "network_id")
    private String networkId;

    private String cidr;

    @Column(name = "gateway_ip")
    private String gatewayIp;

    @Column(name = "start_ip")
    private String startIp;

    @Column(name = "end_ip")
    private String endIp;

    @Column(name = "dns_name_servers")
    private String dnsNameServers;


    public List<String> getDnsNameServers() {
        return dnsNameServers != null ? Arrays.stream(dnsNameServers.split(",")).toList() : List.of();
    }
}