package site.viosmash.infra.dto.response;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Arrays;
import java.util.List;

@Data
@NoArgsConstructor
public class SubnetResponse {

    private String id;

    private String name;

    private String networkId;

    private String cidr;

    private String gatewayIp;

    private List<String> dnsNameServers;

    private String startIp;

    private String endIp;

    private int vlanId;

    private String networkOvs;

    private NetworkResponse network;

    public SubnetResponse(String id, String name, String networkId, String cidr, String gatewayIp, String dnsNameServers, String startIp, String endIp, int vlanId) {
        this.id = id;
        this.name = name;
        this.networkId = networkId;
        this.cidr = cidr;
        this.gatewayIp = gatewayIp;
        this.dnsNameServers = dnsNameServers != null ? Arrays.stream(dnsNameServers.split(",")).toList() : List.of();
        this.startIp = startIp;
        this.endIp = endIp;
        this.vlanId = vlanId;
    }

    public SubnetResponse(String id, String name, String networkId, String cidr, String gatewayIp, String dnsNameServers, String startIp, String endIp, int vlanId, String networkOvs) {
        this.id = id;
        this.name = name;
        this.networkId = networkId;
        this.cidr = cidr;
        this.gatewayIp = gatewayIp;
        this.dnsNameServers = dnsNameServers != null ? Arrays.stream(dnsNameServers.split(",")).toList() : List.of();
        this.startIp = startIp;
        this.endIp = endIp;
        this.vlanId = vlanId;
        this.networkOvs = networkOvs;
    }

    public SubnetResponse(String id, String name, String cidr, String gatewayIp, String dnsNameServers, int vlanId, NetworkResponse network) {
        this.id = id;
        this.name = name;
        this.cidr = cidr;
        this.gatewayIp = gatewayIp;
        this.dnsNameServers = dnsNameServers != null ? Arrays.stream(dnsNameServers.split(",")).toList() : List.of();
        this.vlanId = vlanId;
        this.network = network;
    }
}